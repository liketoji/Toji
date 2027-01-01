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
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

enum class IntegrityStatus {
    VERIFIED,
    HASH_LOGGED,
    MISMATCH
}

data class RemoteModuleEntry(
    val id: String,
    val title: String,
    val description: String,
    val category: String,
    val tier: String,
    val version: String,
    val isSupportedByApp: Boolean,
    val entryHash: String? = null,
    val license: String? = null,
    val repository: String? = null
)

data class RemoteModuleManifest(
    val name: String,
    val author: String,
    val sourceUrl: String,
    val repoFullName: String = "",
    val schemaVersion: Int = 1,
    val generatedAt: String? = null,
    val contentSha256: String = "",
    val expectedSha256: String? = null,
    val integrityStatus: IntegrityStatus = IntegrityStatus.HASH_LOGGED,
    val isCustomServer: Boolean = false,
    val isLocalImport: Boolean = false,
    val checksumSourceUrl: String? = null,
    val modules: List<RemoteModuleEntry>
) {
    val shortSha256: String
        get() = if (contentSha256.length >= 12) contentSha256.take(12) else contentSha256
}

data class CloudSearchOutcome(
    val manifests: List<RemoteModuleManifest>,
    val searchedQuery: String,
    val discoveredRepoCount: Int,
    val isCustomServerQuery: Boolean = false
)

enum class FetchTargetKind {
    PUBLIC_SEARCH,
    GITHUB_REPO,
    CUSTOM_HTTPS,
    INSECURE_HTTP
}

/**
 * Searches GitHub cloud repositories and fetches declarative JSON module manifests over HTTPS.
 * Supports GitHub Pages, custom HTTPS registries, SHA-256 verification via checksums.json / .sha256,
 * strict 512 KB payload caps, and schema validation.
 * Never downloads or executes remote binaries/DEX/JAR/SO code.
 */
class GitHubModuleLoader(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {
    fun classifyTarget(rawInput: String): FetchTargetKind {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return FetchTargetKind.PUBLIC_SEARCH
        if (trimmed.startsWith("http://", ignoreCase = true)) return FetchTargetKind.INSECURE_HTTP

        // Bare "owner" or "owner/repo" shorthand
        if (!trimmed.contains("://") && !trimmed.contains('.')) {
            return FetchTargetKind.GITHUB_REPO
        }

        val withScheme = if (trimmed.startsWith("https://", ignoreCase = true)) trimmed else "https://$trimmed"
        val host = runCatching { URI(withScheme).host?.lowercase() }.getOrNull().orEmpty()
        return when {
            host == "github.com" || host == "www.github.com" -> FetchTargetKind.GITHUB_REPO
            host.isNotEmpty() -> FetchTargetKind.CUSTOM_HTTPS
            else -> FetchTargetKind.GITHUB_REPO
        }
    }

    fun buildCandidateManifestUrls(rawInput: String): List<String> {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) return emptyList()

        if (trimmed.startsWith("http://", ignoreCase = true)) {
            throw SecurityException("Plain HTTP is blocked for security. Use HTTPS.")
        }

        // Support shorthand "username/repo" or single "username" -> username/toji-modules
        if (!trimmed.contains("://") && !trimmed.contains('.')) {
            val clean = trimmed.trim('/')
            val parts = clean.split('/').filter { it.isNotEmpty() }
            if (parts.size == 1) {
                val owner = parts[0]
                return listOf(
                    "https://$owner.github.io/toji-modules/toji-modules.json",
                    "https://$owner.github.io/toji-modules/catalog.json",
                    "https://raw.githubusercontent.com/$owner/toji-modules/main/toji-modules.json",
                    "https://raw.githubusercontent.com/$owner/toji-modules/main/catalog.json"
                )
            } else if (parts.size == 2) {
                val owner = parts[0]
                val repo = parts[1]
                return listOf(
                    "https://$owner.github.io/$repo/toji-modules.json",
                    "https://$owner.github.io/$repo/catalog.json",
                    "https://raw.githubusercontent.com/$owner/$repo/main/toji-modules.json",
                    "https://raw.githubusercontent.com/$owner/$repo/main/catalog.json",
                    "https://raw.githubusercontent.com/$owner/$repo/master/toji-modules.json"
                )
            }
        }

        val withScheme = if (trimmed.startsWith("https://", ignoreCase = true)) {
            trimmed
        } else {
            "https://$trimmed"
        }

        val uri = URI(withScheme)
        val host = uri.host?.lowercase() ?: throw IllegalArgumentException("Invalid HTTPS URL")
        require(uri.scheme.equals("https", ignoreCase = true)) {
            "Plain HTTP is blocked for security. Use HTTPS."
        }

        val cleanBase = withScheme.substringBefore('?').substringBefore('#').trimEnd('/')
        val path = uri.path.orEmpty().trimEnd('/')
        return when {
            host == "github.com" || host == "www.github.com" -> {
                val parts = path.trimStart('/').split('/').filter { it.isNotEmpty() }
                when {
                    parts.size == 1 -> listOf(
                        "https://${parts[0]}.github.io/toji-modules/toji-modules.json",
                        "https://raw.githubusercontent.com/${parts[0]}/toji-modules/main/toji-modules.json",
                        "https://raw.githubusercontent.com/${parts[0]}/toji-modules/main/catalog.json"
                    )
                    parts.size == 2 -> listOf(
                        "https://${parts[0]}.github.io/${parts[1]}/toji-modules.json",
                        "https://${parts[0]}.github.io/${parts[1]}/catalog.json",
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
            path.endsWith(".json", ignoreCase = true) -> listOf(withScheme)
            else -> listOf(
                "$cleanBase/toji-modules.json",
                "$cleanBase/catalog.json"
            )
        }
    }

    /**
     * Fetches declarative manifests from either:
     * - a direct custom HTTPS server / GitHub Pages URL (no GitHub Search fallback),
     * - a GitHub repository/username (direct candidates first, then GitHub REST Search), or
     * - public GitHub repositories matching "toji-modules" when input is blank.
     */
    suspend fun searchAndFetchFromGitHub(targetInput: String): Result<CloudSearchOutcome> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = targetInput.trim()
            val kind = classifyTarget(trimmed)

            if (kind == FetchTargetKind.INSECURE_HTTP) {
                throw SecurityException("Plain HTTP is blocked for security. Use an https:// URL.")
            }

            // 1. Direct custom HTTPS registry (e.g., custom domain, GitHub Pages, or raw JSON URL)
            if (kind == FetchTargetKind.CUSTOM_HTTPS) {
                val candidates = buildCandidateManifestUrls(trimmed)
                var lastError: Throwable? = null
                for (url in candidates) {
                    val direct = fetchManifestStrict(url, isCustomServer = true)
                    if (direct.isSuccess) {
                        val manifest = direct.getOrThrow()
                        return@runCatching CloudSearchOutcome(
                            manifests = listOf(manifest),
                            searchedQuery = trimmed,
                            discoveredRepoCount = 1,
                            isCustomServerQuery = true
                        )
                    }
                    lastError = direct.exceptionOrNull()
                }
                throw (lastError ?: IllegalStateException("No valid module manifest found at this HTTPS URL."))
            }

            // 2. Direct candidate resolution for GitHub repo/username shorthand
            if (kind == FetchTargetKind.GITHUB_REPO && trimmed.isNotEmpty()) {
                val candidates = buildCandidateManifestUrls(trimmed)
                for (url in candidates) {
                    val direct = fetchManifestStrict(url, isCustomServer = false)
                    if (direct.isSuccess) {
                        val manifest = direct.getOrThrow()
                        return@runCatching CloudSearchOutcome(
                            manifests = listOf(manifest),
                            searchedQuery = trimmed,
                            discoveredRepoCount = 1,
                            isCustomServerQuery = false
                        )
                    }
                }
            }

            // 3. Search GitHub cloud repositories via GitHub REST Search API
            val searchTerm = if (trimmed.isEmpty()) {
                "toji-modules in:name,description,topics"
            } else {
                val cleanQuery = trimmed
                    .removePrefix("https://github.com/")
                    .removePrefix("https://www.github.com/")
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
                val owner = fullName.substringBefore('/')
                val repo = fullName.substringAfter('/')
                val urls = listOf(
                    "https://$owner.github.io/$repo/toji-modules.json",
                    "https://raw.githubusercontent.com/$fullName/$branch/toji-modules.json",
                    "https://raw.githubusercontent.com/$fullName/$branch/catalog.json"
                )
                for (manifestUrl in urls) {
                    val result = fetchManifestStrict(manifestUrl, repoFullName = fullName, isCustomServer = false)
                    if (result.isSuccess) {
                        loadedManifests.add(result.getOrThrow())
                        break
                    }
                }
            }

            CloudSearchOutcome(
                manifests = loadedManifests,
                searchedQuery = trimmed.ifEmpty { "toji-modules" },
                discoveredRepoCount = discoveredRepos.size,
                isCustomServerQuery = false
            )
        }
    }

    suspend fun loadManifestFromLocalBytes(
        bytes: ByteArray,
        displayName: String
    ): Result<RemoteModuleManifest> = withContext(Dispatchers.IO) {
        runCatching {
            if (bytes.size > MAX_MANIFEST_BYTES) {
                throw IllegalStateException("Manifest exceeds 512 KB safety limit")
            }
            val sha = computeSha256Hex(bytes)
            parseManifestJson(
                rawJson = String(bytes, Charsets.UTF_8),
                sourceUrl = "local://$displayName",
                repoFullName = displayName,
                contentSha256 = sha,
                expectedSha256 = null,
                integrityStatus = IntegrityStatus.HASH_LOGGED,
                isCustomServer = false,
                isLocalImport = true,
                checksumSourceUrl = null
            )
        }
    }

    suspend fun fetchManifest(rawInput: String): Result<RemoteModuleManifest> = withContext(Dispatchers.IO) {
        runCatching {
            val candidates = buildCandidateManifestUrls(rawInput)
            require(candidates.isNotEmpty()) { "Enter a GitHub repository or HTTPS URL" }
            val isCustom = classifyTarget(rawInput) == FetchTargetKind.CUSTOM_HTTPS
            var lastError: Throwable? = null
            for (url in candidates) {
                val res = fetchManifestStrict(url, isCustomServer = isCustom)
                if (res.isSuccess) return@runCatching res.getOrThrow()
                lastError = res.exceptionOrNull()
            }
            throw (lastError ?: IllegalStateException("No module manifest found"))
        }
    }

    private fun fetchManifestStrict(
        normalizedUrl: String,
        repoFullName: String = "",
        isCustomServer: Boolean = false
    ): Result<RemoteModuleManifest> = runCatching {
        val parsedUri = URI(normalizedUrl)
        if (!parsedUri.scheme.equals("https", ignoreCase = true)) {
            throw SecurityException("Plain HTTP is blocked for security. Use HTTPS.")
        }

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
            val bytes = readLimitedBytes(body.byteStream(), MAX_MANIFEST_BYTES)
                ?: throw IllegalStateException("Manifest exceeds 512 KB safety limit")

            val computedSha = computeSha256Hex(bytes)
            val publishedDigest = fetchPublishedChecksum(normalizedUrl)
            val status = verifyDigest(computedSha, publishedDigest?.first)

            parseManifestJson(
                rawJson = String(bytes, Charsets.UTF_8),
                sourceUrl = normalizedUrl,
                repoFullName = repoFullName,
                contentSha256 = computedSha,
                expectedSha256 = publishedDigest?.first,
                integrityStatus = status,
                isCustomServer = isCustomServer,
                checksumSourceUrl = publishedDigest?.second
            )
        }
    }

    /**
     * Attempts to load a sibling checksums.json or <file>.sha256 digest over HTTPS.
     * Returns Pair(expectedHexDigest, checksumUrl) if published, otherwise null.
     */
    private fun fetchPublishedChecksum(manifestUrl: String): Pair<String, String>? {
        val urlWithoutQuery = manifestUrl.substringBefore('?').substringBefore('#')
        val baseDir = urlWithoutQuery.substringBeforeLast('/', missingDelimiterValue = "")
        val fileName = urlWithoutQuery.substringAfterLast('/', missingDelimiterValue = "")
        if (baseDir.isEmpty() || fileName.isEmpty()) return null

        // 1. Companion checksums.json (produced by Toji's GitHub Actions index builder)
        val checksumsJsonUrl = "$baseDir/checksums.json"
        val fromJson = runCatching {
            val req = Request.Builder()
                .url(checksumsJsonUrl)
                .header("Accept", "application/json")
                .header("User-Agent", "Toji-FileExplorer-Android/1.0")
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use null
                val stream = res.body?.byteStream() ?: return@use null
                val bytes = readLimitedBytes(stream, MAX_CHECKSUM_BYTES) ?: return@use null
                extractChecksumFromJson(String(bytes, Charsets.UTF_8), fileName)
            }
        }.getOrNull()
        if (fromJson != null) return fromJson to checksumsJsonUrl

        // 2. Fallback <manifest>.sha256 file (standard sha256sum format)
        val shaFileUrl = "$urlWithoutQuery.sha256"
        val fromShaFile = runCatching {
            val req = Request.Builder()
                .url(shaFileUrl)
                .header("Accept", "text/plain")
                .header("User-Agent", "Toji-FileExplorer-Android/1.0")
                .build()
            client.newCall(req).execute().use { res ->
                if (!res.isSuccessful) return@use null
                val stream = res.body?.byteStream() ?: return@use null
                val bytes = readLimitedBytes(stream, 4096) ?: return@use null
                extractChecksumFromShaFile(String(bytes, Charsets.UTF_8), fileName)
            }
        }.getOrNull()
        return fromShaFile?.let { it to shaFileUrl }
    }

    private fun extractChecksumFromJson(rawJson: String, fileName: String): String? {
        val root = runCatching { JSONObject(rawJson) }.getOrNull() ?: return null
        val filesObj = root.optJSONObject("files") ?: root
        val candidate = filesObj.optString(fileName).trim().lowercase()
        return candidate.takeIf { SHA256_REGEX.matches(it) }
    }

    private fun extractChecksumFromShaFile(rawText: String, fileName: String): String? {
        val lines = rawText.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.toList()
        val matching = lines.firstOrNull { it.endsWith(fileName, ignoreCase = true) } ?: lines.firstOrNull()
        val token = matching?.split(Regex("\\s+"))?.firstOrNull()?.lowercase().orEmpty()
        return token.takeIf { SHA256_REGEX.matches(it) }
    }

    fun verifyDigest(computedSha256: String, expectedSha256: String?): IntegrityStatus {
        val cleanExpected = expectedSha256?.trim()?.lowercase()?.takeIf { SHA256_REGEX.matches(it) }
            ?: return IntegrityStatus.HASH_LOGGED
        val cleanComputed = computedSha256.trim().lowercase()
        val matches = MessageDigest.isEqual(
            cleanComputed.toByteArray(Charsets.UTF_8),
            cleanExpected.toByteArray(Charsets.UTF_8)
        )
        return if (matches) IntegrityStatus.VERIFIED else IntegrityStatus.MISMATCH
    }

    fun computeSha256Hex(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(bytes)
        val hex = CharArray(digest.size * 2)
        val alphabet = "0123456789abcdef"
        for (i in digest.indices) {
            val v = digest[i].toInt() and 0xFF
            hex[i * 2] = alphabet[v ushr 4]
            hex[i * 2 + 1] = alphabet[v and 0x0F]
        }
        return String(hex)
    }

    private fun readLimitedBytes(stream: java.io.InputStream, maxBytes: Int): ByteArray? = stream.use { input ->
        val buffer = ByteArray(maxBytes + 1)
        var total = 0
        while (total < buffer.size) {
            val read = input.read(buffer, total, buffer.size - total)
            if (read == -1) break
            total += read
        }
        if (total > maxBytes) null else buffer.copyOf(total)
    }

    fun parseManifestJson(
        rawJson: String,
        sourceUrl: String,
        repoFullName: String = "",
        contentSha256: String = computeSha256Hex(rawJson.toByteArray(Charsets.UTF_8)),
        expectedSha256: String? = null,
        integrityStatus: IntegrityStatus = IntegrityStatus.HASH_LOGGED,
        isCustomServer: Boolean = false,
        isLocalImport: Boolean = false,
        checksumSourceUrl: String? = null
    ): RemoteModuleManifest {
        val root = JSONObject(rawJson)
        val name = root.optString("name", "Module Pack").ifBlank { "Module Pack" }
        val author = root.optString("author", "External Registry").ifBlank { "External Registry" }
        val schemaVersion = root.optInt("schemaVersion", 1).coerceAtLeast(1)
        val generatedAt = root.optString("generatedAt").trim().ifBlank { null }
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
                    tier = obj.optString("tier", builtIn?.tier?.name ?: "UTILITY").uppercase(),
                    version = obj.optString("version", builtIn?.version ?: "1.0"),
                    isSupportedByApp = builtIn != null,
                    entryHash = obj.optString("entryHash").trim().ifBlank { null },
                    license = obj.optString("license").trim().ifBlank { null },
                    repository = obj.optString("repository").trim().ifBlank { null }
                )
            )
        }
        return RemoteModuleManifest(
            name = name,
            author = author,
            sourceUrl = sourceUrl,
            repoFullName = repoFullName,
            schemaVersion = schemaVersion,
            generatedAt = generatedAt,
            contentSha256 = contentSha256,
            expectedSha256 = expectedSha256,
            integrityStatus = integrityStatus,
            isCustomServer = isCustomServer,
            isLocalImport = isLocalImport,
            checksumSourceUrl = checksumSourceUrl,
            modules = entries
        )
    }

    companion object {
        private const val MAX_MANIFEST_BYTES = 512 * 1024
        private const val MAX_CHECKSUM_BYTES = 64 * 1024
        private val SHA256_REGEX = Regex("^[a-f0-9]{64}$")

        val SAMPLE_MANIFEST_JSON: String = """
            {
              "schemaVersion": 2,
              "name": "My Toji Modules",
              "author": "your-github-username",
              "modules": [
                {
                  "id": "access.local_workspace",
                  "title": "Local Workspace",
                  "description": "Private sandboxed storage inside Toji.",
                  "category": "ACCESS",
                  "version": "1.0.0"
                },
                {
                  "id": "access.saf_mount",
                  "title": "External Folder Mount",
                  "description": "Mount real device folders via SAF.",
                  "category": "ACCESS",
                  "version": "1.0.0"
                },
                {
                  "id": "standard.file_ops",
                  "title": "Standard File Ops",
                  "description": "Create, rename, copy, move, share, and delete files.",
                  "category": "STANDARD",
                  "version": "1.0.0"
                },
                {
                  "id": "edit.text_editor",
                  "title": "Text & Code Editor",
                  "description": "Edit notes, JSON, Markdown, and code.",
                  "category": "EDIT",
                  "version": "1.0.0"
                }
              ]
            }
        """.trimIndent()
    }
}
