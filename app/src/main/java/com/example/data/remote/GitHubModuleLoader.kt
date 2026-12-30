package com.example.data.remote

import com.example.core.modules.ModuleRegistry
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.net.URI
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
    val modules: List<RemoteModuleEntry>
)

/**
 * Fetches declarative JSON module manifests over HTTPS from GitHub pages / repositories.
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
    fun normalizeGitHubManifestUrl(rawInput: String): Result<String> = runCatching {
        val trimmed = rawInput.trim()
        require(trimmed.isNotEmpty()) { "Enter a GitHub page or raw JSON URL" }
        val withScheme = if (trimmed.startsWith("https://", ignoreCase = true)) {
            trimmed
        } else if (trimmed.startsWith("http://", ignoreCase = true)) {
            throw SecurityException("Only HTTPS URLs are allowed")
        } else {
            "https://$trimmed"
        }

        val uri = URI(withScheme)
        val host = uri.host?.lowercase() ?: throw IllegalArgumentException("Invalid URL host")
        require(uri.scheme.equals("https", ignoreCase = true)) { "Only HTTPS URLs are allowed" }

        val path = uri.path.orEmpty().trimEnd('/')
        when {
            // https://github.com/user/repo -> raw.githubusercontent.com/user/repo/main/toji-modules.json
            host == "github.com" -> {
                val parts = path.trimStart('/').split('/').filter { it.isNotEmpty() }
                if (parts.size == 2) {
                    "https://raw.githubusercontent.com/${parts[0]}/${parts[1]}/main/toji-modules.json"
                } else if (parts.size >= 4 && parts[2] == "blob") {
                    val branchAndPath = parts.drop(3).joinToString("/")
                    "https://raw.githubusercontent.com/${parts[0]}/${parts[1]}/$branchAndPath"
                } else {
                    withScheme
                }
            }
            // https://user.github.io or https://user.github.io/repo -> append toji-modules.json if no .json
            host.endsWith(".github.io") && !path.endsWith(".json", ignoreCase = true) -> {
                "$withScheme/toji-modules.json".replace("//toji-modules.json", "/toji-modules.json")
            }
            else -> withScheme
        }
    }

    suspend fun fetchManifest(rawInput: String): Result<RemoteModuleManifest> = withContext(Dispatchers.IO) {
        runCatching {
            val normalizedUrl = normalizeGitHubManifestUrl(rawInput).getOrThrow()
            val request = Request.Builder()
                .url(normalizedUrl)
                .header("Accept", "application/json")
                .header("User-Agent", "Toji-FileExplorer-Android/1.0")
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("Server returned HTTP ${response.code} for $normalizedUrl")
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
                parseManifestJson(String(bytes, Charsets.UTF_8), normalizedUrl)
            }
        }
    }

    fun parseManifestJson(rawJson: String, sourceUrl: String): RemoteModuleManifest {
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
                  "id": "edit.text_editor",
                  "title": "Text & Code Editor",
                  "description": "Edit notes, JSON, Markdown, and code.",
                  "category": "EDIT",
                  "version": "1.0"
                },
                {
                  "id": "edit.archive_zip",
                  "title": "Archive Studio (ZIP)",
                  "description": "Create and extract ZIP archives.",
                  "category": "EDIT",
                  "version": "1.0"
                }
              ]
            }
        """.trimIndent()
    }
}
