package com.exfile.explorer.data.provider

import com.exfile.explorer.model.FileItem
import com.exfile.explorer.model.RemoteAccount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okio.BufferedSink
import org.json.JSONObject
import java.io.InputStream
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Synology NAS (DSM File Station REST API) provider.
 */
class SynologyDsmProvider(private val account: RemoteAccount) : FileProvider {
    override val providerId: String = account.id
    override val displayName: String = account.name

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    @Volatile
    private var sid: String? = null

    private val baseUrl: String
        get() {
            val scheme = if (account.useHttps) "https" else "http"
            return "$scheme://${account.host}:${account.port}/webapi"
        }

    private fun enc(v: String): String = URLEncoder.encode(v, "UTF-8")

    private fun ensureSession(): String {
        sid?.let { return it }
        val url = "$baseUrl/auth.cgi?api=SYNO.API.Auth&version=3&method=login" +
            "&account=${enc(account.username)}&passwd=${enc(account.passwordOrToken)}&session=FileStation&format=sid"
        val req = Request.Builder().url(url).get().build()
        client.newCall(req).execute().use { resp ->
            val json = JSONObject(resp.body?.string() ?: "{}")
            if (!json.optBoolean("success", false)) {
                val code = json.optJSONObject("error")?.optInt("code") ?: -1
                throw IllegalStateException("Synology login failed (error $code)")
            }
            val token = json.getJSONObject("data").getString("sid")
            sid = token
            return token
        }
    }

    override suspend fun testConnection(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            sid = null
            ensureSession()
            "Connected to Synology DSM (${account.host})"
        }
    }

    override suspend fun listFiles(path: String): Result<List<FileItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val token = ensureSession()
            val clean = path.trim()
            val url = if (clean.isEmpty() || clean == "/") {
                "$baseUrl/entry.cgi?api=SYNO.FileStation.List&version=2&method=list_share&_sid=$token"
            } else {
                "$baseUrl/entry.cgi?api=SYNO.FileStation.List&version=2&method=list&folder_path=${enc(clean)}&additional=%5B%22size%22,%22time%22%5D&_sid=$token"
            }
            val req = Request.Builder().url(url).get().build()
            client.newCall(req).execute().use { resp ->
                val json = JSONObject(resp.body?.string() ?: "{}")
                if (!json.optBoolean("success", false)) {
                    throw IllegalStateException("Synology list failed: $json")
                }
                val data = json.getJSONObject("data")
                val arr = if (clean.isEmpty() || clean == "/") data.getJSONArray("shares") else data.getJSONArray("files")
                val list = mutableListOf<FileItem>()
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val name = obj.getString("name")
                    val itemPath = obj.getString("path")
                    val isDir = obj.optBoolean("isdir", true)
                    val additional = obj.optJSONObject("additional")
                    val size = additional?.optLong("size", 0L) ?: 0L
                    val mtime = (additional?.optJSONObject("time")?.optLong("mtime", 0L) ?: 0L) * 1000L
                    list += FileItem(
                        name = name,
                        path = itemPath,
                        isDirectory = isDir,
                        size = if (isDir) 0L else size,
                        lastModified = mtime,
                        providerId = providerId,
                        isHidden = name.startsWith(".")
                    )
                }
                list
            }
        }
    }

    override suspend fun createDirectory(parentPath: String, name: String): Result<FileItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val token = ensureSession()
                val url = "$baseUrl/entry.cgi?api=SYNO.FileStation.CreateFolder&version=2&method=create" +
                    "&folder_path=${enc(parentPath)}&name=${enc(name)}&_sid=$token"
                client.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
                    val json = JSONObject(resp.body?.string() ?: "{}")
                    if (!json.optBoolean("success", false)) {
                        throw IllegalStateException("Synology mkdir failed: $json")
                    }
                }
                FileItem(name = name, path = "${parentPath.trimEnd('/')}/$name", isDirectory = true, providerId = providerId)
            }
        }

    override suspend fun delete(path: String, isDirectory: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val token = ensureSession()
                val url = "$baseUrl/entry.cgi?api=SYNO.FileStation.Delete&version=2&method=delete" +
                    "&path=${enc(path)}&_sid=$token"
                client.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
                    val json = JSONObject(resp.body?.string() ?: "{}")
                    if (!json.optBoolean("success", false)) {
                        throw IllegalStateException("Synology delete failed: $json")
                    }
                }
            }
        }

    override suspend fun rename(path: String, newName: String): Result<FileItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val token = ensureSession()
                val url = "$baseUrl/entry.cgi?api=SYNO.FileStation.Rename&version=2&method=rename" +
                    "&path=${enc(path)}&name=${enc(newName)}&_sid=$token"
                client.newCall(Request.Builder().url(url).get().build()).execute().use { resp ->
                    val json = JSONObject(resp.body?.string() ?: "{}")
                    if (!json.optBoolean("success", false)) {
                        throw IllegalStateException("Synology rename failed: $json")
                    }
                }
                val parent = path.substringBeforeLast('/', "")
                FileItem(name = newName, path = "$parent/$newName", isDirectory = false, providerId = providerId)
            }
        }

    override suspend fun openInputStream(path: String): Result<InputStream> =
        withContext(Dispatchers.IO) {
            runCatching {
                val token = ensureSession()
                val url = "$baseUrl/entry.cgi?api=SYNO.FileStation.Download&version=2&method=download" +
                    "&path=${enc(path)}&mode=open&_sid=$token"
                val resp = client.newCall(Request.Builder().url(url).get().build()).execute()
                if (!resp.isSuccessful) {
                    resp.close()
                    throw IllegalStateException("Synology download failed: ${resp.code}")
                }
                resp.body?.byteStream() ?: throw IllegalStateException("Empty body")
            }
        }

    override suspend fun uploadFromStream(
        remoteParentPath: String,
        fileName: String,
        inputStream: InputStream,
        size: Long,
        onProgress: (Long) -> Unit
    ): Result<FileItem> = withContext(Dispatchers.IO) {
        runCatching {
            val token = ensureSession()
            val streamBody = object : RequestBody() {
                override fun contentType() = "application/octet-stream".toMediaType()
                override fun contentLength() = if (size > 0) size else -1L
                override fun writeTo(sink: BufferedSink) {
                    val buf = ByteArray(64 * 1024)
                    var total = 0L
                    var read: Int
                    while (inputStream.read(buf).also { read = it } != -1) {
                        sink.write(buf, 0, read)
                        total += read
                        onProgress(total)
                    }
                }
            }
            val multipart = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("api", "SYNO.FileStation.Upload")
                .addFormDataPart("version", "2")
                .addFormDataPart("method", "upload")
                .addFormDataPart("path", remoteParentPath)
                .addFormDataPart("create_parents", "true")
                .addFormDataPart("overwrite", "true")
                .addFormDataPart("file", fileName, streamBody)
                .build()
            val req = Request.Builder()
                .url("$baseUrl/entry.cgi?_sid=$token")
                .post(multipart)
                .build()
            client.newCall(req).execute().use { resp ->
                val json = JSONObject(resp.body?.string() ?: "{}")
                if (!json.optBoolean("success", false)) {
                    throw IllegalStateException("Synology upload failed: $json")
                }
            }
            FileItem(
                name = fileName,
                path = "${remoteParentPath.trimEnd('/')}/$fileName",
                isDirectory = false,
                size = size,
                lastModified = System.currentTimeMillis(),
                providerId = providerId
            )
        }
    }
}
