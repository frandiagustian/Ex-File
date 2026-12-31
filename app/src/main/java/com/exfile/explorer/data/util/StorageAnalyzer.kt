package com.exfile.explorer.data.util

import com.exfile.explorer.data.repository.InstalledAppInfo
import com.exfile.explorer.model.FileCategory
import com.exfile.explorer.model.FileItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.security.MessageDigest

data class StorageAnalysisReport(
    val rootPath: String,
    val totalScannedBytes: Long,
    val categorySizes: Map<FileCategory, Long>,
    val gambarBytes: Long,
    val videoBytes: Long,
    val arsipBytes: Long,
    val audioBytes: Long,
    val dokumenBytes: Long,
    val lainnyaBytes: Long,
    val largeFiles: List<FileItem>,
    val duplicateGroups: List<List<FileItem>>,
    val duplicateWasteBytes: Long,
    val emptyFolders: List<FileItem>,
    val cacheFiles: List<FileItem>,
    val cacheBytes: Long,
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val appsTotalBytes: Long = 0L
)

object StorageAnalyzer {

    suspend fun analyze(
        rootPath: String,
        installedApps: List<InstalledAppInfo> = emptyList(),
        largeThresholdBytes: Long = 50L * 1024 * 1024,
        onProgress: (scannedFiles: Int, currentName: String) -> Unit = { _, _ -> }
    ): StorageAnalysisReport = withContext(Dispatchers.IO) {
        val root = File(rootPath)
        val categorySizes = mutableMapOf<FileCategory, Long>()
        val largeFiles = mutableListOf<FileItem>()
        val emptyFolders = mutableListOf<FileItem>()
        val cacheFiles = mutableListOf<FileItem>()
        val bySize = mutableMapOf<Long, MutableList<File>>()
        var totalBytes = 0L
        var cacheBytes = 0L
        var scannedCount = 0

        if (root.exists()) {
            root.walkTopDown().forEach { file ->
                if (file.isDirectory) {
                    if (file != root && (file.list()?.isEmpty() == true)) {
                        emptyFolders += FileItem(
                            name = file.name,
                            path = file.absolutePath,
                            isDirectory = true,
                            lastModified = file.lastModified()
                        )
                    }
                } else {
                    scannedCount++
                    if (scannedCount % 40 == 0) {
                        onProgress(scannedCount, file.name)
                    }
                    val size = file.length()
                    totalBytes += size
                    val item = FileItem(
                        name = file.name,
                        path = file.absolutePath,
                        isDirectory = false,
                        size = size,
                        lastModified = file.lastModified()
                    )
                    val cat = item.category
                    categorySizes[cat] = (categorySizes[cat] ?: 0L) + size

                    if (size >= largeThresholdBytes) {
                        largeFiles += item
                    }
                    if (size > 1024) {
                        bySize.getOrPut(size) { mutableListOf() }.add(file)
                    }
                    val lower = file.name.lowercase()
                    val pathLower = file.absolutePath.lowercase()
                    if (lower.endsWith(".tmp") ||
                        lower.endsWith(".log") ||
                        lower.endsWith(".bak") ||
                        lower == "thumbs.db" ||
                        pathLower.contains("/cache/") ||
                        pathLower.contains("/.thumbnails/")
                    ) {
                        cacheFiles += item
                        cacheBytes += size
                    }
                }
            }
        }

        val duplicateGroups = mutableListOf<List<FileItem>>()
        var duplicateWaste = 0L
        bySize.values.filter { it.size > 1 }.forEach { candidates ->
            val byHash = candidates.groupBy { quickHash(it) }
            byHash.values.filter { it.size > 1 }.forEach { dupes ->
                val mapped = dupes.map { f ->
                    FileItem(
                        name = f.name,
                        path = f.absolutePath,
                        isDirectory = false,
                        size = f.length(),
                        lastModified = f.lastModified()
                    )
                }
                duplicateGroups += mapped
                duplicateWaste += mapped.drop(1).sumOf { it.size }
            }
        }

        val gambar = categorySizes[FileCategory.IMAGE] ?: 0L
        val video = categorySizes[FileCategory.VIDEO] ?: 0L
        val arsip = categorySizes[FileCategory.ARCHIVE] ?: 0L
        val audio = categorySizes[FileCategory.AUDIO] ?: 0L
        val dokumen = categorySizes[FileCategory.DOCUMENT] ?: 0L
        val lainnya = (categorySizes[FileCategory.OTHER] ?: 0L) +
            (categorySizes[FileCategory.CODE] ?: 0L) +
            (categorySizes[FileCategory.APK] ?: 0L)

        StorageAnalysisReport(
            rootPath = rootPath,
            totalScannedBytes = totalBytes,
            categorySizes = categorySizes,
            gambarBytes = gambar,
            videoBytes = video,
            arsipBytes = arsip,
            audioBytes = audio,
            dokumenBytes = dokumen,
            lainnyaBytes = lainnya,
            largeFiles = largeFiles.sortedByDescending { it.size }.take(100),
            duplicateGroups = duplicateGroups.take(50),
            duplicateWasteBytes = duplicateWaste,
            emptyFolders = emptyFolders.take(100),
            cacheFiles = cacheFiles.take(300),
            cacheBytes = cacheBytes,
            installedApps = installedApps,
            appsTotalBytes = installedApps.sumOf { it.sizeBytes }
        )
    }

    suspend fun deletePaths(paths: List<String>): Int = withContext(Dispatchers.IO) {
        var count = 0
        paths.forEach { p ->
            if (runCatching { File(p).deleteRecursively() }.getOrDefault(false)) {
                count++
            }
        }
        count
    }

    private fun quickHash(file: File): String {
        return runCatching {
            val md = MessageDigest.getInstance("MD5")
            FileInputStream(file).use { fis ->
                val buf = ByteArray(16 * 1024)
                val read = fis.read(buf)
                if (read > 0) md.update(buf, 0, read)
            }
            md.digest().joinToString("") { "%02x".format(it) } + "_${file.length()}"
        }.getOrDefault(file.absolutePath)
    }
}
