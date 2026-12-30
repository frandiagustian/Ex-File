package com.exfile.explorer.data.repository

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageManager
import android.os.Environment
import com.exfile.explorer.data.provider.LocalFileProvider
import com.exfile.explorer.model.FileCategory
import com.exfile.explorer.model.FileItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class InstalledAppInfo(
    val packageName: String,
    val appName: String,
    val versionName: String,
    val apkPath: String,
    val sizeBytes: Long,
    val isSystemApp: Boolean
)

class LibraryRepository(
    private val context: Context,
    private val localProvider: LocalFileProvider
) {
    suspend fun getLibraryFiles(
        category: FileCategory,
        excludedDirs: Set<String> = emptySet(),
        limit: Int = 300
    ): List<FileItem> =
        withContext(Dispatchers.IO) {
            val root = Environment.getExternalStorageDirectory() ?: return@withContext emptyList()
            val results = mutableListOf<FileItem>()
            root.walkTopDown()
                .onEnter { dir ->
                    !dir.name.startsWith(".") &&
                        dir.name != "Android" &&
                        dir.absolutePath !in excludedDirs
                }
                .forEach { file ->
                    if (results.size >= limit) return@forEach
                    if (file.isFile) {
                        val item = localProvider.fileToItem(file)
                        if (item.category == category) {
                            results += item
                        }
                    }
                }
            results.sortedByDescending { it.lastModified }
        }

    suspend fun getRecentFiles(
        excludedDirs: Set<String> = emptySet(),
        limit: Int = 100
    ): List<FileItem> = withContext(Dispatchers.IO) {
        val root = Environment.getExternalStorageDirectory() ?: return@withContext emptyList()
        val cutoff = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
        val results = mutableListOf<FileItem>()
        root.walkTopDown()
            .onEnter { dir ->
                !dir.name.startsWith(".") &&
                    dir.name != "Android" &&
                    dir.absolutePath !in excludedDirs
            }
            .forEach { file ->
                if (file.isFile && file.lastModified() >= cutoff) {
                    results += localProvider.fileToItem(file)
                }
            }
        results.sortedByDescending { it.lastModified }.take(limit)
    }

    suspend fun getInstalledApps(includeSystem: Boolean = false): List<InstalledAppInfo> =
        withContext(Dispatchers.IO) {
            val pm = context.packageManager
            val packages = pm.getInstalledApplications(PackageManager.GET_META_DATA)
            packages.mapNotNull { appInfo ->
                val isSys = (appInfo.flags and ApplicationInfo.FLAG_SYSTEM) != 0
                if (!includeSystem && isSys) return@mapNotNull null
                val pkgInfo = runCatching { pm.getPackageInfo(appInfo.packageName, 0) }.getOrNull()
                val apkFile = File(appInfo.sourceDir)
                InstalledAppInfo(
                    packageName = appInfo.packageName,
                    appName = pm.getApplicationLabel(appInfo).toString(),
                    versionName = pkgInfo?.versionName ?: "1.0",
                    apkPath = appInfo.sourceDir,
                    sizeBytes = if (apkFile.exists()) apkFile.length() else 0L,
                    isSystemApp = isSys
                )
            }.sortedBy { it.appName.lowercase() }
        }

    suspend fun backupApk(app: InstalledAppInfo, destDir: String): Result<File> =
        withContext(Dispatchers.IO) {
            runCatching {
                val src = File(app.apkPath)
                val outDir = File(destDir).apply { mkdirs() }
                val safeName = app.appName.replace(Regex("[^a-zA-Z0-9._-]"), "_")
                val dst = File(outDir, "${safeName}_v${app.versionName}.apk")
                src.copyTo(dst, overwrite = true)
                dst
            }
        }
}
