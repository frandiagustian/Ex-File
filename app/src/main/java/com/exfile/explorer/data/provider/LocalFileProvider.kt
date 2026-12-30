package com.exfile.explorer.data.provider

import android.content.Context
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.os.storage.StorageManager
import android.webkit.MimeTypeMap
import com.exfile.explorer.data.db.RecycleBinDao
import com.exfile.explorer.data.db.RecycleBinEntity
import com.exfile.explorer.model.FileItem
import com.exfile.explorer.model.StorageVolumeInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.InputStream
import java.security.MessageDigest
import java.util.UUID

class LocalFileProvider(
    private val context: Context,
    private val recycleBinDao: RecycleBinDao
) : FileProvider {

    override val providerId: String = "local"
    override val displayName: String = "Local Storage"

    private val trashRoot: File
        get() = File(context.getExternalFilesDir(null) ?: context.filesDir, ".exfile_trash").apply {
            if (!exists()) mkdirs()
        }

    fun getStorageVolumes(): List<StorageVolumeInfo> {
        val volumes = mutableListOf<StorageVolumeInfo>()
        val primary = Environment.getExternalStorageDirectory()
        if (primary != null && primary.exists()) {
            val stat = StatFs(primary.absolutePath)
            volumes += StorageVolumeInfo(
                id = "primary",
                label = "Main Storage",
                path = primary.absolutePath,
                totalBytes = stat.totalBytes,
                freeBytes = stat.availableBytes,
                isRemovable = false
            )
        }

        // Detect SD Card & USB OTG mounted volumes on Android STB
        val externalDirs = context.getExternalFilesDirs(null)
        externalDirs.drop(1).forEachIndexed { idx, dir ->
            if (dir != null) {
                val rootPath = dir.absolutePath.substringBefore("/Android/data")
                val rootFile = File(rootPath)
                if (rootFile.exists() && rootFile.canRead() && volumes.none { it.path == rootPath }) {
                    val stat = runCatching { StatFs(rootPath) }.getOrNull()
                    volumes += StorageVolumeInfo(
                        id = "ext_$idx",
                        label = if (rootPath.contains("usb", ignoreCase = true)) "USB Storage" else "SD Card / External",
                        path = rootPath,
                        totalBytes = stat?.totalBytes ?: 0L,
                        freeBytes = stat?.availableBytes ?: 0L,
                        isRemovable = true
                    )
                }
            }
        }

        // Also scan StorageManager & /storage for USB drives / SD cards on Android TV STB
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val sm = context.getSystemService(Context.STORAGE_SERVICE) as? StorageManager
            sm?.storageVolumes?.forEachIndexed { idx, sv ->
                val dir = sv.directory
                if (dir != null && dir.exists() && dir.canRead() && volumes.none { it.path == dir.absolutePath }) {
                    val stat = runCatching { StatFs(dir.absolutePath) }.getOrNull()
                    volumes += StorageVolumeInfo(
                        id = "sm_$idx",
                        label = sv.getDescription(context) ?: "External Memory",
                        path = dir.absolutePath,
                        totalBytes = stat?.totalBytes ?: 0L,
                        freeBytes = stat?.availableBytes ?: 0L,
                        isRemovable = sv.isRemovable
                    )
                }
            }
        }

        File("/storage").listFiles()?.forEachIndexed { idx, dir ->
            if (dir.isDirectory && dir.canRead() &&
                dir.name !in setOf("emulated", "self") &&
                volumes.none { it.path == dir.absolutePath }
            ) {
                val stat = runCatching { StatFs(dir.absolutePath) }.getOrNull()
                if ((stat?.totalBytes ?: 0L) > 0L) {
                    volumes += StorageVolumeInfo(
                        id = "mnt_$idx",
                        label = if (dir.name.contains("usb", ignoreCase = true)) "USB (${dir.name})" else "Memory (${dir.name})",
                        path = dir.absolutePath,
                        totalBytes = stat?.totalBytes ?: 0L,
                        freeBytes = stat?.availableBytes ?: 0L,
                        isRemovable = true
                    )
                }
            }
        }
        return volumes
    }

    override suspend fun testConnection(): Result<String> = Result.success("Local storage ready")

    override suspend fun listFiles(path: String): Result<List<FileItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(path)
            if (!dir.exists() || !dir.isDirectory) {
                throw IllegalArgumentException("Directory does not exist: $path")
            }
            val children = dir.listFiles() ?: emptyArray()
            children.map { file -> fileToItem(file) }
        }
    }

    fun fileToItem(file: File): FileItem {
        val ext = file.extension.lowercase()
        val mime = if (file.isDirectory) "inode/directory"
        else MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: "*/*"
        val childCount = if (file.isDirectory) file.list()?.size else null
        return FileItem(
            name = file.name,
            path = file.absolutePath,
            isDirectory = file.isDirectory,
            size = if (file.isDirectory) 0L else file.length(),
            lastModified = file.lastModified(),
            mimeType = mime,
            providerId = providerId,
            childCount = childCount,
            isHidden = file.isHidden || file.name.startsWith(".")
        )
    }

    override suspend fun createDirectory(parentPath: String, name: String): Result<FileItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val target = File(parentPath, name)
                if (target.exists()) {
                    return@runCatching fileToItem(target)
                }
                if (!target.mkdirs()) {
                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.R &&
                        !Environment.isExternalStorageManager()
                    ) {
                        throw IllegalStateException("Izin akses semua file belum aktif. Aktifkan di Pengaturan.")
                    }
                    throw IllegalStateException("Gagal membuat folder: ${target.absolutePath}")
                }
                fileToItem(target)
            }
        }

    suspend fun createFile(parentPath: String, name: String): Result<FileItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val target = File(parentPath, name)
                if (!target.exists() && !target.createNewFile()) {
                    throw IllegalStateException("Failed to create file: ${target.absolutePath}")
                }
                fileToItem(target)
            }
        }

    override suspend fun delete(path: String, isDirectory: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val target = File(path)
                if (target.exists()) {
                    if (!target.deleteRecursively()) {
                        throw IllegalStateException("Unable to delete: $path")
                    }
                }
            }
        }

    suspend fun moveToRecycleBin(path: String): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val source = File(path)
            if (!source.exists()) return@runCatching
            val id = UUID.randomUUID().toString()
            val trashFile = File(trashRoot, "${id}_${source.name}")
            val size = calculateSize(source)
            val isDir = source.isDirectory
            val moved = source.renameTo(trashFile)
            if (!moved) {
                source.copyRecursively(trashFile, overwrite = true)
                source.deleteRecursively()
            }
            recycleBinDao.upsert(
                RecycleBinEntity(
                    id = id,
                    originalPath = source.absolutePath,
                    trashPath = trashFile.absolutePath,
                    name = source.name,
                    size = size,
                    isDirectory = isDir,
                    deletedAt = System.currentTimeMillis()
                )
            )
        }
    }

    suspend fun restoreFromRecycleBin(entity: RecycleBinEntity): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val trashFile = File(entity.trashPath)
            val origFile = File(entity.originalPath)
            origFile.parentFile?.mkdirs()
            if (trashFile.exists()) {
                if (!trashFile.renameTo(origFile)) {
                    trashFile.copyRecursively(origFile, overwrite = true)
                    trashFile.deleteRecursively()
                }
            }
            recycleBinDao.deleteById(entity.id)
        }
    }

    suspend fun emptyRecycleBin(): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            recycleBinDao.getAll().forEach { File(it.trashPath).deleteRecursively() }
            recycleBinDao.clearAll()
        }
    }

    override suspend fun rename(path: String, newName: String): Result<FileItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val src = File(path)
                val dst = File(src.parentFile, newName)
                if (!src.renameTo(dst)) {
                    throw IllegalStateException("Rename failed")
                }
                fileToItem(dst)
            }
        }

    suspend fun copyLocal(sourcePath: String, destDirPath: String): Result<FileItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val src = File(sourcePath)
                var dst = File(destDirPath, src.name)
                if (dst.exists()) {
                    val base = src.nameWithoutExtension
                    val ext = if (src.extension.isNotEmpty()) ".${src.extension}" else ""
                    dst = File(destDirPath, "${base}_copy_${System.currentTimeMillis() % 10000}$ext")
                }
                if (src.isDirectory) {
                    src.copyRecursively(dst, overwrite = false)
                } else {
                    src.copyTo(dst, overwrite = false)
                }
                fileToItem(dst)
            }
        }

    suspend fun moveLocal(sourcePath: String, destDirPath: String): Result<FileItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val src = File(sourcePath)
                val dst = File(destDirPath, src.name)
                if (!src.renameTo(dst)) {
                    if (src.isDirectory) {
                        src.copyRecursively(dst, overwrite = true)
                        src.deleteRecursively()
                    } else {
                        src.copyTo(dst, overwrite = true)
                        src.delete()
                    }
                }
                fileToItem(dst)
            }
        }

    override suspend fun openInputStream(path: String): Result<InputStream> =
        withContext(Dispatchers.IO) {
            runCatching { FileInputStream(File(path)) }
        }

    override suspend fun uploadFromStream(
        remoteParentPath: String,
        fileName: String,
        inputStream: InputStream,
        size: Long,
        onProgress: (Long) -> Unit
    ): Result<FileItem> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = File(remoteParentPath).apply { if (!exists()) mkdirs() }
            val target = File(dir, fileName)
            target.outputStream().use { out ->
                val buffer = ByteArray(64 * 1024)
                var total = 0L
                var read: Int
                while (inputStream.read(buffer).also { read = it } != -1) {
                    out.write(buffer, 0, read)
                    total += read
                    onProgress(total)
                }
                out.flush()
            }
            fileToItem(target)
        }
    }

    suspend fun searchRecursive(
        rootPath: String,
        query: String,
        excludedDirs: Set<String> = emptySet(),
        maxResults: Int = 200
    ): List<FileItem> =
        withContext(Dispatchers.IO) {
            val results = mutableListOf<FileItem>()
            val q = query.trim().lowercase()
            if (q.isEmpty()) return@withContext results
            val root = File(rootPath)
            if (!root.exists()) return@withContext results

            val queue = ArrayDeque<File>()
            queue.add(root)
            while (queue.isNotEmpty() && results.size < maxResults) {
                val current = queue.removeFirst()
                if (current.absolutePath in excludedDirs) continue
                val children = current.listFiles() ?: continue
                for (child in children) {
                    if (child.absolutePath in excludedDirs) continue
                    if (child.name.lowercase().contains(q)) {
                        results += fileToItem(child)
                        if (results.size >= maxResults) break
                    }
                    if (child.isDirectory && !child.name.startsWith(".")) {
                        queue.addLast(child)
                    }
                }
            }
            results
        }

    suspend fun computeHash(path: String, algorithm: String = "MD5"): String =
        withContext(Dispatchers.IO) {
            val digest = MessageDigest.getInstance(algorithm)
            FileInputStream(File(path)).use { fis ->
                val buffer = ByteArray(64 * 1024)
                var read: Int
                while (fis.read(buffer).also { read = it } != -1) {
                    digest.update(buffer, 0, read)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }

    private fun calculateSize(file: File): Long {
        if (!file.isDirectory) return file.length()
        return file.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
