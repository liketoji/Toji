package com.example.data.remote

import com.example.core.modules.ModuleRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class RemoteModuleEntry(
    val id: String,
    val title: String,
    val description: String,
    val category: String,
    val version: String,
    val isSupportedByApp: Boolean
)

data class RemoteModuleManifest(
    val name: String,
    val author: String,
    val sourceUrl: String,
    val repoFullName: String = "",
    val modules: List<RemoteModuleEntry>
)

data class CloudSearchOutcome(
    val manifests: List<RemoteModuleManifest>,
    val searchedQuery: String,
    val discoveredRepoCount: Int
)

/**
 * Searches GitHub cloud repositories and fetches declarative JSON module manifests over HTTPS.
 * Enforces HTTPS-only, size caps, and strict JSON schema parsing.
 * Never downloads or executes remote binaries/DEX/JAR/SO code.
 */
class GitHubModuleLoader(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {
    fun buildCandidateManifestUrls(rawInput: String): List<String> {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return emptyList()

        // Support shorthand "username/repo" or single "username" -> username/toji-modules
        if (!trimmed.contains("://") && !trimmed.contains('.')) {
            val clean = trimmed.trim('/')
            val parts = clean.split('/').filter { it.isNotEmpty() }
            if (parts.size == 1) {
                val owner = parts[0]
                return listOf(
                    "https://raw.githubusercontent.com/$owner/toji-modules/main/toji-modules.json",
                    "https://raw.githubusercontent.com/$owner/toji-modules/main/catalog.json",
                    "https://$owner.github.io/toji-modules/toji-modules.json"
                )
            } else if (parts.size == 2) {
                val owner = parts[0]
                val repo = parts[1]
                return listOf(
                    "https://raw.githubusercontent.com/$owner/$repo/main/toji-modules.json",
                    "https://raw.githubusercontent.com/$owner/$repo/main/catalog.json",
                    "https://raw.githubusercontent.com/$owner/$repo/master/toji-modules.json"
                )
            }
        }

        val withScheme = when {
            trimmed.startsWith("https://", ignoreCase = true) -> trimmed
            trimmed.startsWith("http://", ignoreCase = true) -> throw SecurityException("Only HTTPS URLs are allowed")
            else -> "https://$trimmed"
        }

        val uri = URI(withScheme)
        val host = uri.host?.lowercase() ?: throw IllegalArgumentException("Invalid GitHub URL")
        require(uri.scheme.equals("https", ignoreCase = true)) { "Only HTTPS URLs are allowed" }

        val path = uri.path.orEmpty().trimEnd('/')
        return when {
            host == "github.com" -> {
                val parts = path.trimStart('/').split('/').filter { it.isNotEmpty() }
                when {
                    parts.size == 1 -> listOf(
                        "https://raw.githubusercontent.com/${parts[0]}/toji-modules/main/toji-modules.json",
                        "https://raw.githubusercontent.com/${parts[0]}/toji-modules/main/catalog.json"
                    )
                    parts.size == 2 -> listOf(
                        "https://raw.githubusercontent.com/${parts[0]}/${parts[1]}/main/toji-modules.json",
                        "https://raw.githubusercontent.com/${parts[0]}/${parts[1]}/main/catalog.json",
                        "https://raw.githubusercontent.com/${parts[0]}/${parts[1]}/master/toji-modules.json"
                    )
                    parts.size >= 4 && parts[2] == "blob" -> {
                        val branchAndPath = parts.drop(3).joinToString("/")
                        listOf("https://raw.githubusercontent.com/${parts[0]}/${parts[1]}/$branchAndPath")
                    }
                    else -> listOf(withScheme)
                }
            }
            host.endsWith(".github.io") && !path.endsWith(".json", ignoreCase = true) -> {
                listOf(
                    "$withScheme/toji-modules.json".replace("//toji-modules.json", "/toji-modules.json"),
                    "$withScheme/catalog.json".replace("//catalog.json", "/catalog.json")
                )
            }
            else -> listOf(withScheme)
        }
    }

    /**
     * Searches GitHub cloud repositories for Toji modules:
     * - If targetInput is non-blank, tries direct repo/URL candidates first, then searches GitHub repos for that term.
     * - If targetInput is blank, searches public GitHub repos matching "toji-modules".
     */
    suspend fun searchAndFetchFromGitHub(targetInput: String): Result<CloudSearchOutcome> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = targetInput.trim()

            // 1. Direct candidate URL resolution when user specifies a repo, username, or URL
            if (trimmed.isNotEmpty()) {
                val candidates = buildCandidateManifestUrls(trimmed)
                for (url in candidates) {
                    val direct = fetchManifestStrict(url)
                    if (direct.isSuccess) {
                        val manifest = direct.getOrThrow()
                        return@runCatching CloudSearchOutcome(
                            manifests = listOf(manifest),
                            searchedQuery = trimmed,
                            discoveredRepoCount = 1
                        )
                    }
                }
            }

            // 2. Search GitHub cloud repositories via GitHub REST Search API
            val searchTerm = if (trimmed.isEmpty()) {
                "toji-modules in:name,description,topics"
            } else {
                val cleanQuery = trimmed
                    .removePrefix("https://github.com/")
                    .removePrefix("http://github.com/")
                    .trim('/')
                if (cleanQuery.contains('/') && !cleanQuery.contains(' ')) {
                    val owner = cleanQuery.substringBefore('/')
                    val repo = cleanQuery.substringAfter('/')
                    "user:$owner $repo"
                } else if (!cleanQuery.contains(' ') && !cleanQuery.contains('.')) {
                    "user:$cleanQuery toji"
                } else {
                    "$cleanQuery toji-modules"
                }
            }

            val encoded = URLEncoder.encode(searchTerm, "UTF-8")
            val apiUrl = "https://api.github.com/search/repositories?q=$encoded&sort=updated&per_page=8"
            val apiRequest = Request.Builder()
                .url(apiUrl)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "Toji-FileExplorer-Android/1.0")
                .build()

            val discoveredRepos = client.newCall(apiRequest).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("GitHub search returned HTTP ${response.code}")
                }
                val body = response.body?.string().orEmpty()
                val json = JSONObject(body)
                val items = json.optJSONArray("items") ?: JSONArray()
                buildList {
                    for (i in 0 until items.length()) {
                        val obj = items.optJSONObject(i) ?: continue
                        val fullName = obj.optString("full_name").trim()
                        val defaultBranch = obj.optString("default_branch", "main").ifBlank { "main" }
                        if (fullName.isNotEmpty()) {
                            add(fullName to defaultBranch)
                        }
                    }
                }
            }

            val loadedManifests = mutableListOf<RemoteModuleManifest>()
            for ((fullName, branch) in discoveredRepos) {
                val urls = listOf(
                    "https://raw.githubusercontent.com/$fullName/$branch/toji-modules.json",
                    "https://raw.githubusercontent.com/$fullName/$branch/catalog.json"
                )
                for (manifestUrl in urls) {
                    val result = fetchManifestStrict(manifestUrl, repoFullName = fullName)
                    if (result.isSuccess) {
                        loadedManifests.add(result.getOrThrow())
                        break
                    }
                }
            }

            CloudSearchOutcome(
                manifests = loadedManifests,
                searchedQuery = trimmed.ifEmpty { "toji-modules" },
                discoveredRepoCount = discoveredRepos.size
            )
        }
    }

    suspend fun fetchManifest(rawInput: String): Result<RemoteModuleManifest> = withContext(Dispatchers.IO) {
        runCatching {
            val candidates = buildCandidateManifestUrls(rawInput)
            require(candidates.isNotEmpty()) { "Enter a GitHub repository or URL" }
            var lastError: Throwable? = null
            for (url in candidates) {
                val res = fetchManifestStrict(url)
                if (res.isSuccess) return@runCatching res.getOrThrow()
                lastError = res.exceptionOrNull()
            }
            throw (lastError ?: IllegalStateException("No module manifest found"))
        }
    }

    private fun fetchManifestStrict(
        normalizedUrl: String,
        repoFullName: String = ""
    ): Result<RemoteModuleManifest> = runCatching {
        val request = Request.Builder()
            .url(normalizedUrl)
            .header("Accept", "application/json")
            .header("User-Agent", "Toji-FileExplorer-Android/1.0")
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                throw IllegalStateException("HTTP ${response.code} for $normalizedUrl")
            }
            val body = response.body ?: throw IllegalStateException("Empty response body")
            val bytes = body.byteStream().use { stream ->
                val buffer = ByteArray(MAX_MANIFEST_BYTES + 1)
                var total = 0
                while (total < buffer.size) {
                    val read = stream.read(buffer, total, buffer.size - total)
                    if (read == -1) break
                    total += read
                }
                if (total > MAX_MANIFEST_BYTES) {
                    throw IllegalStateException("Manifest exceeds 512 KB safety limit")
                }
                buffer.copyOf(total)
            }
            parseManifestJson(String(bytes, Charsets.UTF_8), normalizedUrl, repoFullName)
        }
    }

    fun parseManifestJson(
        rawJson: String,
        sourceUrl: String,
        repoFullName: String = ""
    ): RemoteModuleManifest {
        val root = JSONObject(rawJson)
        val name = root.optString("name", "GitHub Module Pack").ifBlank { "GitHub Module Pack" }
        val author = root.optString("author", "External Repo").ifBlank { "External Repo" }
        val modulesArray: JSONArray = root.optJSONArray("modules")
            ?: throw IllegalArgumentException("Manifest JSON is missing a \"modules\" array")

        val entries = mutableListOf<RemoteModuleEntry>()
        for (i in 0 until modulesArray.length()) {
            val obj = modulesArray.optJSONObject(i) ?: continue
            val id = obj.optString("id").trim()
            if (id.isEmpty()) continue
            val builtIn = ModuleRegistry.byId(id)
            entries.add(
                RemoteModuleEntry(
                    id = id,
                    title = obj.optString("title", builtIn?.title ?: id),
                    description = obj.optString("description", builtIn?.shortDescription ?: "Module descriptor"),
                    category = obj.optString("category", builtIn?.category?.name ?: "STANDARD"),
                    version = obj.optString("version", builtIn?.version ?: "1.0"),
                    isSupportedByApp = builtIn != null
                )
            )
        }
        return RemoteModuleManifest(
            name = name,
            author = author,
            sourceUrl = sourceUrl,
            repoFullName = repoFullName,
            modules = entries
        )
    }

    companion object {
        private const val MAX_MANIFEST_BYTES = 512 * 1024

        val SAMPLE_MANIFEST_JSON: String = """
            {
              "name": "My Toji Modules",
              "author": "your-github-username",
              "modules": [
                {
                  "id": "access.local_workspace",
                  "title": "Local Workspace",
                  "description": "Private sandboxed storage inside Toji.",
                  "category": "ACCESS",
                  "version": "1.0"
                },
                {
                  "id": "access.saf_mount",
                  "title": "External Folder Mount",
                  "description": "Mount real device folders via SAF.",
                  "category": "ACCESS",
                  "version": "1.0"
                },
                {
                  "id": "standard.file_ops",
                  "title": "Standard File Ops",
                  "description": "Create, rename, copy, move, share, and delete files.",
                  "category": "STANDARD",
                  "version": "1.0"
                },
                {
                  "id": "edit.text_editor",
                  "title": "Text & Code Editor",
                  "description": "Edit notes, JSON, Markdown, and code.",
                  "category": "EDIT",
                  "version": "1.0"
                }
              ]
            }
        """.trimIndent()
    }
}
