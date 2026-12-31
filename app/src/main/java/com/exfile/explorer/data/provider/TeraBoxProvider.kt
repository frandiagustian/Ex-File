package com.exfile.explorer.data.provider

import com.exfile.explorer.model.FileItem
import com.exfile.explorer.model.RemoteAccount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.InputStream
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Native TeraBox API provider using TeraBox session cookie (ndus=...).
 */
class TeraBoxProvider(private val account: RemoteAccount) : FileProvider {
    override val providerId: String = account.id
    override val displayName: String = account.name

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private fun cookieHeader(): String {
        val raw = account.passwordOrToken.trim()
        return if (raw.contains("=")) raw else "ndus=$raw"
    }

    override suspend fun testConnection(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://www.terabox.com/api/list?dir=%2F&num=10&page=1")
                .header("Cookie", cookieHeader())
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/120.0.0.0 Safari/537.36")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val json = JSONObject(resp.body?.string() ?: "{}")
                val errno = json.optInt("errno", -1)
                if (errno != 0) throw IllegalStateException("TeraBox auth error ($errno) — gunakan Login Web atau tempel cookie ndus")
                "Connected to TeraBox"
            }
        }
    }

    override suspend fun listFiles(path: String): Result<List<FileItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val dir = path.ifBlank { "/" }
            val encDir = URLEncoder.encode(dir, "UTF-8")
            val req = Request.Builder()
                .url("https://www.terabox.com/api/list?dir=$encDir&num=200&page=1&order=name")
                .header("Cookie", cookieHeader())
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 Chrome/120.0.0.0 Safari/537.36")
                .get()
                .build()
            client.newCall(req).execute().use { resp ->
                val json = JSONObject(resp.body?.string() ?: "{}")
                if (json.optInt("errno", -1) != 0) {
                    throw IllegalStateException("TeraBox list error: ${json.optInt("errno")}")
                }
                val arr = json.optJSONArray("list") ?: return@use emptyList()
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    FileItem(
                        name = o.getString("server_filename"),
                        path = o.getString("path"),
                        isDirectory = o.optInt("isdir", 0) == 1,
                        size = o.optLong("size", 0L),
                        lastModified = o.optLong("server_mtime", 0L) * 1000L,
                        providerId = providerId,
                        remoteId = o.optString("fs_id")
                    )
                }
            }
        }
    }

    override suspend fun createDirectory(parentPath: String, name: String): Result<FileItem> =
        Result.failure(UnsupportedOperationException("Create folder in TeraBox not yet supported"))

    override suspend fun delete(path: String, isDirectory: Boolean): Result<Unit> =
        Result.failure(UnsupportedOperationException("Delete in TeraBox not yet supported"))

    override suspend fun rename(path: String, newName: String): Result<FileItem> =
        Result.failure(UnsupportedOperationException("Rename in TeraBox not yet supported"))

    override suspend fun openInputStream(path: String): Result<InputStream> =
        Result.failure(UnsupportedOperationException("Gunakan browser web untuk mengunduh dari TeraBox"))

    override suspend fun uploadFromStream(
        remoteParentPath: String,
        fileName: String,
        inputStream: InputStream,
        size: Long,
        onProgress: (Long) -> Unit
    ): Result<FileItem> = Result.failure(UnsupportedOperationException("Upload API TeraBox tidak tersedia"))
}
