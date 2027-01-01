package com.example.data.local

import com.example.core.model.FileEntry
import com.example.core.model.ProviderType
import com.example.core.model.StorageRoot
import com.example.core.modules.ModuleRegistry
import com.example.core.modules.RegisteredModuleState
import com.example.data.remote.RemoteModuleManifest
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import java.util.UUID

class TojiRepository(
    private val database: TojiDatabase
) {
    val moduleStates: Flow<List<RegisteredModuleState>> =
        database.moduleStateDao().observeAll().map { saved ->
            val savedMap = saved.associateBy { it.moduleId }
            ModuleRegistry.modules.map { module ->
                val row = savedMap[module.id]
                RegisteredModuleState(
                    module = module,
                    isInstalled = row?.enabled == true,
                    sourceUrl = row?.sourceUrl
                )
            }
        }

    val savedSources: Flow<List<ModuleSourceEntity>> = database.moduleSourceDao().observeAll()

    val bookmarks: Flow<List<BookmarkEntity>> = database.bookmarkDao().observeAll()

    val mountedRoots: Flow<List<StorageRoot>> = database.mountedRootDao().observeAll().map { rows ->
        rows.map { row ->
            StorageRoot(
                id = row.id,
                label = row.label,
                pathOrUri = row.treeUri,
                providerType = ProviderType.SAF,
                subtitle = "Device Folder",
                isBuiltIn = false
            )
        }
    }

    val recentFiles: Flow<List<RecentFileEntity>> = database.recentFileDao().observeRecent()

    suspend fun setModuleInstalled(moduleId: String, installed: Boolean, sourceUrl: String? = null) {
        if (ModuleRegistry.byId(moduleId) == null) return
        if (installed) {
            database.moduleStateDao().upsert(
                ModuleStateEntity(
                    moduleId = moduleId,
                    enabled = true,
                    sourceUrl = sourceUrl,
                    updatedAt = System.currentTimeMillis()
                )
            )
        } else {
            database.moduleStateDao().delete(moduleId)
        }
    }

    suspend fun uninstallAllModules() {
        database.moduleStateDao().clearAll()
    }

    suspend fun saveSource(manifest: RemoteModuleManifest) {
        database.moduleSourceDao().upsert(
            ModuleSourceEntity(
                normalizedUrl = manifest.sourceUrl,
                displayName = manifest.name,
                author = manifest.author,
                moduleCount = manifest.modules.size,
                lastFetchedAt = System.currentTimeMillis(),
                contentSha256 = manifest.contentSha256,
                integrityStatus = manifest.integrityStatus.name,
                isCustomServer = manifest.isCustomServer
            )
        )
    }

    suspend fun removeSource(url: String) {
        database.moduleSourceDao().deleteByUrl(url)
    }

    suspend fun addBookmark(entry: FileEntry) {
        database.bookmarkDao().insert(
            BookmarkEntity(
                label = entry.name,
                rootId = entry.rootId,
                pathOrUri = entry.pathOrUri,
                providerType = entry.providerType.name
            )
        )
    }

    suspend fun removeBookmark(pathOrUri: String) {
        database.bookmarkDao().deleteByPath(pathOrUri)
    }

    suspend fun addMountedRoot(label: String, treeUri: String): StorageRoot {
        val id = "saf_${UUID.randomUUID()}"
        val cleanLabel = label.ifBlank { "Mounted Folder" }
        database.mountedRootDao().insert(
            MountedRootEntity(
                id = id,
                label = cleanLabel,
                treeUri = treeUri
            )
        )
        return StorageRoot(
            id = id,
            label = cleanLabel,
            pathOrUri = treeUri,
            providerType = ProviderType.SAF,
            subtitle = "Device Folder"
        )
    }

    suspend fun removeMountedRoot(id: String) {
        database.mountedRootDao().deleteById(id)
    }

    suspend fun recordRecent(entry: FileEntry) {
        if (entry.isDirectory) return
        database.recentFileDao().upsert(
            RecentFileEntity(
                pathOrUri = entry.pathOrUri,
                name = entry.name,
                rootId = entry.rootId,
                providerType = entry.providerType.name,
                mimeType = entry.mimeType,
                sizeBytes = entry.sizeBytes,
                openedAt = System.currentTimeMillis()
            )
        )
    }

    suspend fun removeRecent(pathOrUri: String) {
        database.recentFileDao().deleteByPath(pathOrUri)
    }

    suspend fun clearRecents() {
        database.recentFileDao().clearAll()
    }
}
