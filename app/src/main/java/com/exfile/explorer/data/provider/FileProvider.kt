package com.exfile.explorer.data.provider

import com.exfile.explorer.model.FileItem
import java.io.InputStream
import java.io.OutputStream

/**
 * Unified abstraction for local storage, LAN (SMB/FTP/SFTP), NAS (Synology/WebDAV/Nextcloud),
 * and Cloud providers (Google Drive, Dropbox, OneDrive, Box).
 */
interface FileProvider {
    val providerId: String
    val displayName: String

    suspend fun testConnection(): Result<String>
    suspend fun listFiles(path: String): Result<List<FileItem>>
    suspend fun createDirectory(parentPath: String, name: String): Result<FileItem>
    suspend fun delete(path: String, isDirectory: Boolean): Result<Unit>
    suspend fun rename(path: String, newName: String): Result<FileItem>
    suspend fun openInputStream(path: String): Result<InputStream>
    suspend fun uploadFromStream(
        remoteParentPath: String,
        fileName: String,
        inputStream: InputStream,
        size: Long,
        onProgress: (Long) -> Unit = {}
    ): Result<FileItem>

    suspend fun downloadToStream(
        remotePath: String,
        outputStream: OutputStream,
        onProgress: (Long) -> Unit = {}
    ): Result<Unit> {
        return runCatching {
            openInputStream(remotePath).getOrThrow().use { input ->
                val buffer = ByteArray(64 * 1024)
                var total = 0L
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    outputStream.write(buffer, 0, read)
                    total += read
                    onProgress(total)
                }
                outputStream.flush()
            }
        }
    }
}
