package com.exfile.explorer.sync

import com.exfile.explorer.data.db.ExFileDatabase
import com.exfile.explorer.data.db.SyncBaselineEntity
import com.exfile.explorer.data.db.SyncLogEntity
import com.exfile.explorer.data.provider.FileProvider
import com.exfile.explorer.data.provider.ProviderFactory
import com.exfile.explorer.model.ConflictPolicy
import com.exfile.explorer.model.FileItem
import com.exfile.explorer.model.ProviderType
import com.exfile.explorer.model.RemoteAccount
import com.exfile.explorer.model.SyncDirection
import com.exfile.explorer.model.SyncPair
import com.exfile.explorer.model.SyncProgress
import com.exfile.explorer.model.SyncStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * 3-way stateful sync engine (Local <-> Remote <-> Baseline) supporting Two-Way,
 * Upload-Only, Download-Only, and Mirror modes with conflict resolution and exclude patterns.
 */
class SyncEngine(private val db: ExFileDatabase) {

    private val _progress = MutableStateFlow<SyncProgress?>(null)
    val progress: StateFlow<SyncProgress?> = _progress

    suspend fun runSync(pairId: String): Result<String> = withContext(Dispatchers.IO) {
        val pairEntity = db.syncPairDao().getById(pairId)
            ?: return@withContext Result.failure(IllegalArgumentException("Sync pair not found"))
        val accountEntity = db.remoteAccountDao().getById(pairEntity.remoteAccountId)
            ?: return@withContext Result.failure(IllegalArgumentException("Remote account not found"))

        val account = RemoteAccount(
            id = accountEntity.id,
            name = accountEntity.name,
            type = ProviderType.valueOf(accountEntity.type),
            host = accountEntity.host,
            port = accountEntity.port,
            username = accountEntity.username,
            passwordOrToken = com.exfile.explorer.security.SecureCrypto.decrypt(accountEntity.passwordOrToken),
            refreshToken = com.exfile.explorer.security.SecureCrypto.decrypt(accountEntity.refreshToken),
            shareOrBasePath = accountEntity.shareOrBasePath,
            useHttps = accountEntity.useHttps,
            createdAt = accountEntity.createdAt
        )
        val direction = SyncDirection.valueOf(pairEntity.direction)
        val conflictPolicy = ConflictPolicy.valueOf(pairEntity.conflictPolicy)
        val provider = ProviderFactory.create(account)
        val localRoot = File(pairEntity.localPath).apply { if (!exists()) mkdirs() }
        val remoteRoot = pairEntity.remotePath.ifBlank { "/" }
        val excludes = parseExcludes(pairEntity.excludePatterns)

        db.syncPairDao().upsert(pairEntity.copy(lastSyncStatus = SyncStatus.RUNNING.name))
        _progress.value = SyncProgress(syncPairId = pairId, isRunning = true)

        var uploaded = 0
        var downloaded = 0
        var deleted = 0
        var conflicts = 0
        var errors = 0

        return@withContext runCatching {
            val localMap = scanLocalTree(localRoot, excludes)
            val remoteMap = scanRemoteTree(provider, remoteRoot, excludes)
            val baselineMap = db.syncBaselineDao().getForPair(pairId).associateBy { it.relativePath }

            val allKeys = (localMap.keys + remoteMap.keys + baselineMap.keys).sorted()
            val newBaselines = mutableListOf<SyncBaselineEntity>()

            allKeys.forEachIndexed { index, relPath ->
                val localFile = localMap[relPath]
                val remoteItem = remoteMap[relPath]
                val base = baselineMap[relPath]

                _progress.value = SyncProgress(
                    syncPairId = pairId,
                    isRunning = true,
                    currentFile = relPath,
                    processedFiles = index + 1,
                    totalFiles = allKeys.size
                )

                try {
                    when {
                        // Case 1: Only on local
                        localFile != null && remoteItem == null -> {
                            val wasInBaseline = base != null
                            if (wasInBaseline && direction == SyncDirection.TWO_WAY) {
                                // Deleted on remote -> delete local
                                localFile.deleteRecursively()
                                deleted++
                                log(pairId, "DELETE_LOCAL", relPath, "Deleted remotely; removed local copy")
                            } else if (direction != SyncDirection.DOWNLOAD_ONLY) {
                                if (localFile.isDirectory) {
                                    ensureRemoteDir(provider, remoteRoot, relPath)
                                } else {
                                    uploadFile(provider, remoteRoot, relPath, localFile)
                                    uploaded++
                                    log(pairId, "UPLOAD", relPath, "Uploaded ${localFile.length()} bytes")
                                }
                                newBaselines += baseline(pairId, relPath, localFile.length(), localFile.lastModified(), localFile.length(), localFile.lastModified(), localFile.isDirectory)
                            }
                        }

                        // Case 2: Only on remote
                        localFile == null && remoteItem != null -> {
                            val wasInBaseline = base != null
                            if (wasInBaseline && (direction == SyncDirection.TWO_WAY || direction == SyncDirection.MIRROR_REMOTE)) {
                                // Deleted locally -> delete remote
                                provider.delete(remoteItem.path, remoteItem.isDirectory).getOrThrow()
                                deleted++
                                log(pairId, "DELETE_REMOTE", relPath, "Deleted locally; removed remote copy")
                            } else if (direction == SyncDirection.MIRROR_REMOTE) {
                                provider.delete(remoteItem.path, remoteItem.isDirectory).getOrThrow()
                                deleted++
                                log(pairId, "DELETE_REMOTE", relPath, "Mirror cleanup")
                            } else if (direction != SyncDirection.UPLOAD_ONLY) {
                                val targetLocal = File(localRoot, relPath)
                                if (remoteItem.isDirectory) {
                                    targetLocal.mkdirs()
                                } else {
                                    downloadFile(provider, remoteItem.path, targetLocal)
                                    downloaded++
                                    log(pairId, "DOWNLOAD", relPath, "Downloaded ${remoteItem.size} bytes")
                                }
                                newBaselines += baseline(pairId, relPath, targetLocal.length(), targetLocal.lastModified(), remoteItem.size, remoteItem.lastModified, remoteItem.isDirectory)
                            }
                        }

                        // Case 3: Exists on both sides
                        localFile != null && remoteItem != null -> {
                            if (localFile.isDirectory || remoteItem.isDirectory) {
                                newBaselines += baseline(pairId, relPath, 0L, localFile.lastModified(), 0L, remoteItem.lastModified, true)
                            } else {
                                val localChanged = base == null || localFile.length() != base.localSize || kotlin.math.abs(localFile.lastModified() - base.localModified) > 2000
                                val remoteChanged = base == null || remoteItem.size != base.remoteSize || kotlin.math.abs(remoteItem.lastModified - base.remoteModified) > 2000

                                if (localChanged && !remoteChanged && direction != SyncDirection.DOWNLOAD_ONLY) {
                                    uploadFile(provider, remoteRoot, relPath, localFile)
                                    uploaded++
                                    log(pairId, "UPLOAD", relPath, "Updated remote")
                                } else if (!localChanged && remoteChanged && direction != SyncDirection.UPLOAD_ONLY && direction != SyncDirection.MIRROR_REMOTE) {
                                    downloadFile(provider, remoteItem.path, localFile)
                                    downloaded++
                                    log(pairId, "DOWNLOAD", relPath, "Updated local")
                                } else if (localChanged && remoteChanged && localFile.length() != remoteItem.size) {
                                    conflicts++
                                    resolveConflict(provider, remoteRoot, relPath, localFile, remoteItem, conflictPolicy, pairId)
                                }
                                newBaselines += baseline(pairId, relPath, localFile.length(), localFile.lastModified(), remoteItem.size, remoteItem.lastModified, false)
                            }
                        }
                    }
                } catch (e: Exception) {
                    errors++
                    log(pairId, "ERROR", relPath, e.message ?: "Unknown sync error", isError = true)
                }
            }

            db.syncBaselineDao().deleteForPair(pairId)
            db.syncBaselineDao().upsertAll(newBaselines)

            val summary = "↑$uploaded ↓$downloaded 🗑$deleted ⚠$conflicts" + if (errors > 0) " ❌$errors" else ""
            val status = if (errors > 0) SyncStatus.PARTIAL_ERROR else SyncStatus.SUCCESS
            db.syncPairDao().upsert(
                pairEntity.copy(
                    lastSyncTime = System.currentTimeMillis(),
                    lastSyncStatus = status.name,
                    lastSyncSummary = summary
                )
            )
            _progress.value = null
            summary
        }.onFailure { err ->
            db.syncPairDao().upsert(
                pairEntity.copy(
                    lastSyncTime = System.currentTimeMillis(),
                    lastSyncStatus = SyncStatus.FAILED.name,
                    lastSyncSummary = err.message ?: "Sync failed"
                )
            )
            log(pairId, "ERROR", pairEntity.name, err.message ?: "Sync failed", isError = true)
            _progress.value = null
        }
    }

    private suspend fun resolveConflict(
        provider: FileProvider,
        remoteRoot: String,
        relPath: String,
        localFile: File,
        remoteItem: FileItem,
        policy: ConflictPolicy,
        pairId: String
    ) {
        when (policy) {
            ConflictPolicy.KEEP_NEWER -> {
                if (localFile.lastModified() >= remoteItem.lastModified) {
                    uploadFile(provider, remoteRoot, relPath, localFile)
                    log(pairId, "CONFLICT", relPath, "Kept newer local copy (uploaded)")
                } else {
                    downloadFile(provider, remoteItem.path, localFile)
                    log(pairId, "CONFLICT", relPath, "Kept newer remote copy (downloaded)")
                }
            }
            ConflictPolicy.KEEP_BOTH -> {
                val baseName = localFile.nameWithoutExtension
                val ext = if (localFile.extension.isNotEmpty()) ".${localFile.extension}" else ""
                val conflictCopy = File(localFile.parentFile, "${baseName}_conflict_${System.currentTimeMillis() % 10000}$ext")
                localFile.copyTo(conflictCopy, overwrite = true)
                downloadFile(provider, remoteItem.path, localFile)
                log(pairId, "CONFLICT", relPath, "Kept both copies (${conflictCopy.name})")
            }
            ConflictPolicy.OVERWRITE_REMOTE -> {
                uploadFile(provider, remoteRoot, relPath, localFile)
                log(pairId, "CONFLICT", relPath, "Overwrote remote with local")
            }
            ConflictPolicy.OVERWRITE_LOCAL -> {
                downloadFile(provider, remoteItem.path, localFile)
                log(pairId, "CONFLICT", relPath, "Overwrote local with remote")
            }
            ConflictPolicy.SKIP -> {
                log(pairId, "CONFLICT", relPath, "Skipped conflicted file")
            }
        }
    }

    private suspend fun uploadFile(provider: FileProvider, remoteRoot: String, relPath: String, localFile: File) {
        val parentRel = relPath.substringBeforeLast('/', "")
        val remoteParent = if (parentRel.isEmpty()) remoteRoot else "${remoteRoot.trimEnd('/')}/$parentRel"
        if (parentRel.isNotEmpty()) {
            ensureRemoteDir(provider, remoteRoot, parentRel)
        }
        FileInputStream(localFile).use { fis ->
            provider.uploadFromStream(remoteParent, localFile.name, fis, localFile.length()).getOrThrow()
        }
    }

    private suspend fun downloadFile(provider: FileProvider, remotePath: String, localFile: File) {
        localFile.parentFile?.mkdirs()
        FileOutputStream(localFile).use { fos ->
            provider.downloadToStream(remotePath, fos).getOrThrow()
        }
    }

    private suspend fun ensureRemoteDir(provider: FileProvider, remoteRoot: String, relDir: String) {
        var current = remoteRoot.trimEnd('/').ifEmpty { "" }
        for (segment in relDir.split('/').filter { it.isNotEmpty() }) {
            val next = "$current/$segment"
            runCatching { provider.createDirectory(current.ifEmpty { "/" }, segment) }
            current = next
        }
    }

    private fun scanLocalTree(root: File, excludes: List<Regex>): Map<String, File> {
        val map = mutableMapOf<String, File>()
        val rootPath = root.absolutePath
        root.walkTopDown().forEach { f ->
            if (f == root) return@forEach
            val rel = f.absolutePath.removePrefix(rootPath).trimStart(File.separatorChar).replace(File.separatorChar, '/')
            if (excludes.none { it.matches(f.name) || it.matches(rel) }) {
                map[rel] = f
            }
        }
        return map
    }

    private suspend fun scanRemoteTree(
        provider: FileProvider,
        rootPath: String,
        excludes: List<Regex>
    ): Map<String, FileItem> {
        val map = mutableMapOf<String, FileItem>()
        val baseClean = rootPath.trimEnd('/')
        val queue = ArrayDeque<String>()
        queue.add(rootPath.ifBlank { "/" })
        while (queue.isNotEmpty()) {
            val dir = queue.removeFirst()
            val children = provider.listFiles(dir).getOrElse { emptyList() }
            for (item in children) {
                val rel = item.path.removePrefix(baseClean).trimStart('/')
                if (rel.isEmpty()) continue
                if (excludes.any { it.matches(item.name) || it.matches(rel) }) continue
                map[rel] = item
                if (item.isDirectory) {
                    queue.addLast(item.path)
                }
            }
        }
        return map
    }

    private fun parseExcludes(patterns: String): List<Regex> {
        return patterns.split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .map { glob ->
                val regex = "^" + glob.replace(".", "\\.").replace("*", ".*").replace("?", ".") + "$"
                Regex(regex, RegexOption.IGNORE_CASE)
            }
    }

    private fun baseline(
        pairId: String,
        relPath: String,
        localSize: Long,
        localMod: Long,
        remoteSize: Long,
        remoteMod: Long,
        isDir: Boolean
    ) = SyncBaselineEntity(
        key = "$pairId::$relPath",
        syncPairId = pairId,
        relativePath = relPath,
        localSize = localSize,
        localModified = localMod,
        remoteSize = remoteSize,
        remoteModified = remoteMod,
        isDirectory = isDir
    )

    private suspend fun log(pairId: String, action: String, path: String, details: String, isError: Boolean = false) {
        db.syncLogDao().insert(
            SyncLogEntity(
                syncPairId = pairId,
                timestamp = System.currentTimeMillis(),
                action = action,
                filePath = path,
                details = details,
                isError = isError
            )
        )
    }
}
