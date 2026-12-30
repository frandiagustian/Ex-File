package com.exfile.explorer.model

import java.text.DecimalFormat
import kotlin.math.log10
import kotlin.math.pow

enum class FileCategory {
    FOLDER, IMAGE, VIDEO, AUDIO, DOCUMENT, ARCHIVE, APK, CODE, OTHER
}

enum class SortField {
    NAME, SIZE, DATE, TYPE
}

enum class SortOrder {
    ASC, DESC
}

enum class ViewMode {
    LIST, GRID
}

data class FileItem(
    val name: String,
    val path: String,
    val isDirectory: Boolean,
    val size: Long = 0L,
    val lastModified: Long = 0L,
    val mimeType: String = "*/*",
    val providerId: String = "local",
    val remoteId: String? = null,
    val childCount: Int? = null,
    val isHidden: Boolean = name.startsWith("."),
    val md5: String? = null,
    val thumbnailUrl: String? = null
) {
    val extension: String
        get() = if (isDirectory) "" else name.substringAfterLast('.', "").lowercase()

    val category: FileCategory
        get() = when {
            isDirectory -> FileCategory.FOLDER
            extension in setOf("jpg", "jpeg", "png", "gif", "webp", "bmp", "heic", "svg") -> FileCategory.IMAGE
            extension in setOf("mp4", "mkv", "avi", "mov", "wmv", "flv", "webm", "ts", "m3u8") -> FileCategory.VIDEO
            extension in setOf("mp3", "wav", "flac", "aac", "ogg", "m4a", "wma", "opus") -> FileCategory.AUDIO
            extension in setOf("pdf", "doc", "docx", "xls", "xlsx", "ppt", "pptx", "txt", "md", "csv", "rtf") -> FileCategory.DOCUMENT
            extension in setOf("zip", "rar", "7z", "tar", "gz", "bz2", "xz") -> FileCategory.ARCHIVE
            extension == "apk" -> FileCategory.APK
            extension in setOf("kt", "java", "py", "js", "ts", "json", "xml", "html", "css", "sh", "yml", "yaml", "ini", "conf", "log") -> FileCategory.CODE
            else -> FileCategory.OTHER
        }

    fun formattedSize(): String {
        if (isDirectory) {
            return childCount?.let { "$it items" } ?: "Folder"
        }
        if (size <= 0L) return "0 B"
        val units = arrayOf("B", "KB", "MB", "GB", "TB")
        val digitGroups = (log10(size.toDouble()) / log10(1024.0)).toInt().coerceIn(0, units.lastIndex)
        return DecimalFormat("#,##0.#").format(size / 1024.0.pow(digitGroups.toDouble())) + " " + units[digitGroups]
    }
}

data class StorageVolumeInfo(
    val id: String,
    val label: String,
    val path: String,
    val totalBytes: Long,
    val freeBytes: Long,
    val isRemovable: Boolean = false
) {
    val usedBytes: Long get() = (totalBytes - freeBytes).coerceAtLeast(0L)
    val usedFraction: Float get() = if (totalBytes > 0) (usedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}
