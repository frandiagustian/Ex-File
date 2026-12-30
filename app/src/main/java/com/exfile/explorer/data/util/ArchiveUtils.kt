package com.exfile.explorer.data.util

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedInputStream
import java.io.BufferedOutputStream
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object ArchiveUtils {

    suspend fun compressToZip(
        sourcePaths: List<String>,
        outputZipPath: String,
        onProgress: (String) -> Unit = {}
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val outFile = File(outputZipPath)
            outFile.parentFile?.mkdirs()
            ZipOutputStream(BufferedOutputStream(FileOutputStream(outFile))).use { zos ->
                for (path in sourcePaths) {
                    val file = File(path)
                    if (file.exists()) {
                        addFileToZip(zos, file, file.name, onProgress)
                    }
                }
            }
            outFile
        }
    }

    private fun addFileToZip(
        zos: ZipOutputStream,
        file: File,
        entryName: String,
        onProgress: (String) -> Unit
    ) {
        if (file.isDirectory) {
            val dirEntry = if (entryName.endsWith("/")) entryName else "$entryName/"
            zos.putNextEntry(ZipEntry(dirEntry))
            zos.closeEntry()
            file.listFiles()?.forEach { child ->
                addFileToZip(zos, child, "$entryName/${child.name}", onProgress)
            }
        } else {
            onProgress(file.name)
            zos.putNextEntry(ZipEntry(entryName))
            BufferedInputStream(FileInputStream(file)).use { bis ->
                bis.copyTo(zos, bufferSize = 64 * 1024)
            }
            zos.closeEntry()
        }
    }

    suspend fun extractZip(
        zipPath: String,
        destDirPath: String,
        onProgress: (String) -> Unit = {}
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val destDir = File(destDirPath).apply { mkdirs() }
            val canonicalDest = destDir.canonicalPath
            ZipInputStream(BufferedInputStream(FileInputStream(zipPath))).use { zis ->
                var entry: ZipEntry?
                while (zis.nextEntry.also { entry = it } != null) {
                    val current = entry!!
                    val outFile = File(destDir, current.name)
                    // Zip-slip protection
                    if (!outFile.canonicalPath.startsWith(canonicalDest + File.separator) &&
                        outFile.canonicalPath != canonicalDest
                    ) {
                        throw SecurityException("Blocked zip slip entry: ${current.name}")
                    }
                    onProgress(current.name)
                    if (current.isDirectory) {
                        outFile.mkdirs()
                    } else {
                        outFile.parentFile?.mkdirs()
                        BufferedOutputStream(FileOutputStream(outFile)).use { bos ->
                            zis.copyTo(bos, bufferSize = 64 * 1024)
                        }
                    }
                    zis.closeEntry()
                }
            }
            destDir
        }
    }
}
