package com.example.data.storage

import android.net.Uri
import com.example.core.model.ArchiveEntryInfo
import com.example.core.model.BreadcrumbSegment
import com.example.core.model.FileEntry
import com.example.core.model.FileInspection
import com.example.core.model.StorageRoot
import com.example.core.model.StorageStats

interface StorageProvider {
    suspend fun listChildren(root: StorageRoot, directoryPathOrUri: String): Result<List<FileEntry>>
    suspend fun search(root: StorageRoot, directoryPathOrUri: String, query: String): Result<List<FileEntry>>
    suspend fun createFolder(root: StorageRoot, parentPathOrUri: String, name: String): Result<FileEntry>
    suspend fun createTextFile(root: StorageRoot, parentPathOrUri: String, name: String, content: String = ""): Result<FileEntry>
    suspend fun rename(root: StorageRoot, entry: FileEntry, newName: String): Result<FileEntry>
    suspend fun delete(root: StorageRoot, entry: FileEntry): Result<Unit>
    suspend fun copy(root: StorageRoot, entry: FileEntry, targetDirPathOrUri: String): Result<FileEntry>
    suspend fun move(root: StorageRoot, entry: FileEntry, targetDirPathOrUri: String): Result<FileEntry>
    suspend fun readText(entry: FileEntry): Result<String>
    suspend fun writeText(entry: FileEntry, content: String): Result<Unit>
    suspend fun inspect(entry: FileEntry): Result<FileInspection>
    suspend fun buildBreadcrumbs(root: StorageRoot, currentPathOrUri: String): List<BreadcrumbSegment>
    suspend fun getShareUri(entry: FileEntry): Uri?
    suspend fun listArchiveEntries(entry: FileEntry): Result<List<ArchiveEntryInfo>>
    suspend fun extractArchive(root: StorageRoot, archiveEntry: FileEntry, targetDirPathOrUri: String): Result<Int>
    suspend fun getStorageStats(root: StorageRoot): StorageStats
}
