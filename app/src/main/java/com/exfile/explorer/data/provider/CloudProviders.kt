package com.exfile.explorer.data.provider

import com.exfile.explorer.model.FileItem
import com.exfile.explorer.model.RemoteAccount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import org.json.JSONObject
import java.io.InputStream
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

private fun cloudHttpClient() = OkHttpClient.Builder()
    .connectTimeout(15, TimeUnit.SECONDS)
    .readTimeout(45, TimeUnit.SECONDS)
    .writeTimeout(60, TimeUnit.SECONDS)
    .build()

/**
 * Google Drive REST API v3 Provider.
 * Expects OAuth2 access token in account.passwordOrToken.
 */
class GoogleDriveProvider(private val account: RemoteAccount) : FileProvider {
    override val providerId: String = account.id
    override val displayName: String = account.name
    private val client = cloudHttpClient()

    @Volatile
    private var currentToken: String = account.passwordOrToken

    private val folderIdCache = java.util.concurrent.ConcurrentHashMap<String, String>().apply {
        put("", "root")
        put("/", "root")
    }

    private fun authReq(url: String): Request.Builder = Request.Builder()
        .url(url)
        .header("Authorization", "Bearer $currentToken")

    private fun tryRefreshToken(): Boolean {
        if (account.refreshToken.isBlank()) return false
        return runCatching {
            val form = okhttp3.FormBody.Builder()
                .add("client_id", OAuthHelper.DEFAULT_GOOGLE_CLIENT_ID)
                .add("client_secret", OAuthHelper.DEFAULT_GOOGLE_CLIENT_SECRET)
                .add("refresh_token", account.refreshToken)
                .add("grant_type", "refresh_token")
                .build()
            val req = Request.Builder().url("https://oauth2.googleapis.com/token").post(form).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching false
                val token = JSONObject(resp.body?.string() ?: "{}").optString("access_token")
                if (token.isNotBlank()) {
                    currentToken = token
                    true
                } else false
            }
        }.getOrDefault(false)
    }

    suspend fun getAccountAndQuota(): Pair<String, Pair<Long, Long>>? = withContext(Dispatchers.IO) {
        runCatching {
            val req = authReq("https://www.googleapis.com/drive/v3/about?fields=user(emailAddress),storageQuota(usage,limit)").get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val json = JSONObject(resp.body?.string() ?: "{}")
                val email = json.optJSONObject("user")?.optString("emailAddress").orEmpty()
                val quota = json.optJSONObject("storageQuota")
                val usage = quota?.optString("usage")?.toLongOrNull() ?: 0L
                val limit = quota?.optString("limit")?.toLongOrNull() ?: 0L
                email to (usage to limit)
            }
        }.getOrNull()
    }

    override suspend fun testConnection(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val req = authReq("https://www.googleapis.com/drive/v3/about?fields=user").get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Google Drive error ${resp.code}")
                val json = JSONObject(resp.body?.string() ?: "{}")
                val email = json.optJSONObject("user")?.optString("emailAddress").orEmpty()
                "Connected to Google Drive ($email)"
            }
        }
    }

    private fun resolveFolderId(path: String): String {
        val clean = path.trim('/')
        if (clean.isEmpty()) return "root"
        folderIdCache[clean]?.let { return it }
        var parentId = "root"
        var builtPath = ""
        for (segment in clean.split('/')) {
            builtPath = if (builtPath.isEmpty()) segment else "$builtPath/$segment"
            val cached = folderIdCache[builtPath]
            if (cached != null) {
                parentId = cached
                continue
            }
            val q = URLEncoder.encode("name='$segment' and '$parentId' in parents and trashed=false and mimeType='application/vnd.google-apps.folder'", "UTF-8")
            val url = "https://www.googleapis.com/drive/v3/files?q=$q&fields=files(id,name)"
            var resp = client.newCall(authReq(url).get().build()).execute()
            if (resp.code == 401 && tryRefreshToken()) {
                resp.close()
                resp = client.newCall(authReq(url).get().build()).execute()
            }
            resp.use { r ->
                if (!r.isSuccessful) throw IllegalStateException("Drive resolve error ${r.code}")
                val files = JSONObject(r.body?.string() ?: "{}").optJSONArray("files")
                if (files == null || files.length() == 0) {
                    throw IllegalStateException("Folder not found: $segment")
                }
                parentId = files.getJSONObject(0).getString("id")
                folderIdCache[builtPath] = parentId
            }
        }
        return parentId
    }

    private fun resolveFileId(path: String): String {
        val clean = path.trim('/')
        val parentPath = clean.substringBeforeLast('/', "")
        val name = clean.substringAfterLast('/')
        val parentId = if (parentPath.isEmpty()) "root" else resolveFolderId(parentPath)
        val q = URLEncoder.encode("name='$name' and '$parentId' in parents and trashed=false", "UTF-8")
        val url = "https://www.googleapis.com/drive/v3/files?q=$q&fields=files(id)"
        client.newCall(authReq(url).get().build()).execute().use { resp ->
            val files = JSONObject(resp.body?.string() ?: "{}").optJSONArray("files")
            if (files == null || files.length() == 0) throw IllegalStateException("File not found: $path")
            return files.getJSONObject(0).getString("id")
        }
    }

    override suspend fun listFiles(path: String): Result<List<FileItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val folderId = resolveFolderId(path)
            val q = URLEncoder.encode("'$folderId' in parents and trashed=false", "UTF-8")
            val url = "https://www.googleapis.com/drive/v3/files?q=$q&orderBy=folder,name&pageSize=200&fields=files(id,name,mimeType,size,modifiedTime)"
            var resp = client.newCall(authReq(url).get().build()).execute()
            if (resp.code == 401 && tryRefreshToken()) {
                resp.close()
                resp = client.newCall(authReq(url).get().build()).execute()
            }
            resp.use { r ->
                if (!r.isSuccessful) throw IllegalStateException("Google Drive list failed: ${r.code}")
                val arr = JSONObject(r.body?.string() ?: "{}").optJSONArray("files") ?: return@use emptyList()
                val base = path.trimEnd('/')
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    val name = o.getString("name")
                    val mime = o.optString("mimeType", "*/*")
                    val isDir = mime == "application/vnd.google-apps.folder"
                    FileItem(
                        name = name,
                        path = "$base/$name",
                        isDirectory = isDir,
                        size = if (isDir) 0L else o.optString("size", "0").toLongOrNull() ?: 0L,
                        lastModified = System.currentTimeMillis(),
                        mimeType = mime,
                        providerId = providerId,
                        remoteId = o.getString("id")
                    )
                }
            }
        }
    }

    override suspend fun createDirectory(parentPath: String, name: String): Result<FileItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val parentId = resolveFolderId(parentPath)
                val body = JSONObject().apply {
                    put("name", name)
                    put("mimeType", "application/vnd.google-apps.folder")
                    put("parents", org.json.JSONArray().put(parentId))
                }.toString().toRequestBody("application/json".toMediaType())
                val req = authReq("https://www.googleapis.com/drive/v3/files").post(body).build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("Drive mkdir failed: ${resp.code}")
                    val json = JSONObject(resp.body?.string() ?: "{}")
                    FileItem(
                        name = name,
                        path = "${parentPath.trimEnd('/')}/$name",
                        isDirectory = true,
                        providerId = providerId,
                        remoteId = json.optString("id")
                    )
                }
            }
        }

    override suspend fun delete(path: String, isDirectory: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val id = resolveFileId(path)
                val req = authReq("https://www.googleapis.com/drive/v3/files/$id").delete().build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("Drive delete failed: ${resp.code}")
                }
            }
        }

    override suspend fun rename(path: String, newName: String): Result<FileItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val id = resolveFileId(path)
                val body = JSONObject().put("name", newName).toString().toRequestBody("application/json".toMediaType())
                val req = authReq("https://www.googleapis.com/drive/v3/files/$id").patch(body).build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("Drive rename failed: ${resp.code}")
                }
                val parent = path.substringBeforeLast('/', "")
                FileItem(name = newName, path = "$parent/$newName", isDirectory = false, providerId = providerId, remoteId = id)
            }
        }

    override suspend fun openInputStream(path: String): Result<InputStream> =
        withContext(Dispatchers.IO) {
            runCatching {
                val id = resolveFileId(path)
                val req = authReq("https://www.googleapis.com/drive/v3/files/$id?alt=media").get().build()
                val resp = client.newCall(req).execute()
                if (!resp.isSuccessful) {
                    resp.close()
                    throw IllegalStateException("Drive download failed: ${resp.code}")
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
            val parentId = resolveFolderId(remoteParentPath)
            val meta = JSONObject().apply {
                put("name", fileName)
                put("parents", org.json.JSONArray().put(parentId))
            }.toString()
            val initReq = authReq("https://www.googleapis.com/upload/drive/v3/files?uploadType=resumable")
                .header("X-Upload-Content-Length", size.toString())
                .post(meta.toRequestBody("application/json; charset=UTF-8".toMediaType()))
                .build()
            val uploadUrl = client.newCall(initReq).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Drive upload init failed: ${resp.code}")
                resp.header("Location") ?: throw IllegalStateException("Missing upload Location")
            }
            val putBody = object : RequestBody() {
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
            client.newCall(Request.Builder().url(uploadUrl).put(putBody).build()).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Drive upload failed: ${resp.code}")
                val json = JSONObject(resp.body?.string() ?: "{}")
                FileItem(
                    name = fileName,
                    path = "${remoteParentPath.trimEnd('/')}/$fileName",
                    isDirectory = false,
                    size = size,
                    lastModified = System.currentTimeMillis(),
                    providerId = providerId,
                    remoteId = json.optString("id")
                )
            }
        }
    }
}

/**
 * Dropbox API v2 Provider.
 */
class DropboxProvider(private val account: RemoteAccount) : FileProvider {
    override val providerId: String = account.id
    override val displayName: String = account.name
    private val client = cloudHttpClient()

    override suspend fun testConnection(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://api.dropboxapi.com/2/users/get_current_account")
                .header("Authorization", "Bearer ${account.passwordOrToken}")
                .post("null".toRequestBody("application/json".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Dropbox error ${resp.code}")
                val json = JSONObject(resp.body?.string() ?: "{}")
                "Connected to Dropbox (${json.optString("email")})"
            }
        }
    }

    override suspend fun listFiles(path: String): Result<List<FileItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val dbxPath = if (path == "/" || path.isBlank()) "" else path.trimEnd('/')
            val body = JSONObject().put("path", dbxPath).toString()
                .toRequestBody("application/json".toMediaType())
            val req = Request.Builder()
                .url("https://api.dropboxapi.com/2/files/list_folder")
                .header("Authorization", "Bearer ${account.passwordOrToken}")
                .post(body)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Dropbox list failed: ${resp.code}")
                val entries = JSONObject(resp.body?.string() ?: "{}").optJSONArray("entries") ?: return@use emptyList()
                (0 until entries.length()).map { i ->
                    val o = entries.getJSONObject(i)
                    val tag = o.optString(".tag")
                    FileItem(
                        name = o.getString("name"),
                        path = o.getString("path_display"),
                        isDirectory = tag == "folder",
                        size = if (tag == "folder") 0L else o.optLong("size", 0L),
                        lastModified = System.currentTimeMillis(),
                        providerId = providerId,
                        remoteId = o.optString("id")
                    )
                }
            }
        }
    }

    override suspend fun createDirectory(parentPath: String, name: String): Result<FileItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val full = "${parentPath.trimEnd('/')}/$name"
                val body = JSONObject().put("path", full).toString().toRequestBody("application/json".toMediaType())
                val req = Request.Builder()
                    .url("https://api.dropboxapi.com/2/files/create_folder_v2")
                    .header("Authorization", "Bearer ${account.passwordOrToken}")
                    .post(body)
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("Dropbox mkdir failed: ${resp.code}")
                }
                FileItem(name = name, path = full, isDirectory = true, providerId = providerId)
            }
        }

    override suspend fun delete(path: String, isDirectory: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val body = JSONObject().put("path", path).toString().toRequestBody("application/json".toMediaType())
                val req = Request.Builder()
                    .url("https://api.dropboxapi.com/2/files/delete_v2")
                    .header("Authorization", "Bearer ${account.passwordOrToken}")
                    .post(body)
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("Dropbox delete failed: ${resp.code}")
                }
            }
        }

    override suspend fun rename(path: String, newName: String): Result<FileItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val parent = path.substringBeforeLast('/', "")
                val newPath = "$parent/$newName"
                val body = JSONObject().put("from_path", path).put("to_path", newPath)
                    .toString().toRequestBody("application/json".toMediaType())
                val req = Request.Builder()
                    .url("https://api.dropboxapi.com/2/files/move_v2")
                    .header("Authorization", "Bearer ${account.passwordOrToken}")
                    .post(body)
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("Dropbox rename failed: ${resp.code}")
                }
                FileItem(name = newName, path = newPath, isDirectory = false, providerId = providerId)
            }
        }

    override suspend fun openInputStream(path: String): Result<InputStream> =
        withContext(Dispatchers.IO) {
            runCatching {
                val arg = JSONObject().put("path", path).toString()
                val req = Request.Builder()
                    .url("https://content.dropboxapi.com/2/files/download")
                    .header("Authorization", "Bearer ${account.passwordOrToken}")
                    .header("Dropbox-API-Arg", arg)
                    .post("".toRequestBody("application/octet-stream".toMediaType()))
                    .build()
                val resp = client.newCall(req).execute()
                if (!resp.isSuccessful) {
                    resp.close()
                    throw IllegalStateException("Dropbox download failed: ${resp.code}")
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
            val full = "${remoteParentPath.trimEnd('/')}/$fileName"
            val arg = JSONObject().put("path", full).put("mode", "overwrite").toString()
            val body = object : RequestBody() {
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
            val req = Request.Builder()
                .url("https://content.dropboxapi.com/2/files/upload")
                .header("Authorization", "Bearer ${account.passwordOrToken}")
                .header("Dropbox-API-Arg", arg)
                .post(body)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("Dropbox upload failed: ${resp.code}")
            }
            FileItem(
                name = fileName,
                path = full,
                isDirectory = false,
                size = size,
                lastModified = System.currentTimeMillis(),
                providerId = providerId
            )
        }
    }
}

/**
 * Microsoft OneDrive Graph API v1.0 Provider.
 */
class OneDriveProvider(private val account: RemoteAccount) : FileProvider {
    override val providerId: String = account.id
    override val displayName: String = account.name
    private val client = cloudHttpClient()

    private fun itemEndpoint(path: String): String {
        val clean = path.trim('/')
        return if (clean.isEmpty()) "https://graph.microsoft.com/v1.0/me/drive/root"
        else "https://graph.microsoft.com/v1.0/me/drive/root:/$clean:"
    }

    override suspend fun testConnection(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url("https://graph.microsoft.com/v1.0/me/drive")
                .header("Authorization", "Bearer ${account.passwordOrToken}")
                .get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("OneDrive error ${resp.code}")
                "Connected to OneDrive"
            }
        }
    }

    override suspend fun listFiles(path: String): Result<List<FileItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val url = "${itemEndpoint(path)}/children"
            val req = Request.Builder()
                .url(url)
                .header("Authorization", "Bearer ${account.passwordOrToken}")
                .get().build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("OneDrive list failed: ${resp.code}")
                val arr = JSONObject(resp.body?.string() ?: "{}").optJSONArray("value") ?: return@use emptyList()
                val base = path.trimEnd('/')
                (0 until arr.length()).map { i ->
                    val o = arr.getJSONObject(i)
                    val name = o.getString("name")
                    val isDir = o.has("folder")
                    FileItem(
                        name = name,
                        path = "$base/$name",
                        isDirectory = isDir,
                        size = if (isDir) 0L else o.optLong("size", 0L),
                        lastModified = System.currentTimeMillis(),
                        providerId = providerId,
                        remoteId = o.optString("id")
                    )
                }
            }
        }
    }

    override suspend fun createDirectory(parentPath: String, name: String): Result<FileItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val url = "${itemEndpoint(parentPath)}/children"
                val body = JSONObject().put("name", name).put("folder", JSONObject())
                    .toString().toRequestBody("application/json".toMediaType())
                val req = Request.Builder()
                    .url(url)
                    .header("Authorization", "Bearer ${account.passwordOrToken}")
                    .post(body).build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("OneDrive mkdir failed: ${resp.code}")
                }
                FileItem(name = name, path = "${parentPath.trimEnd('/')}/$name", isDirectory = true, providerId = providerId)
            }
        }

    override suspend fun delete(path: String, isDirectory: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url(itemEndpoint(path))
                    .header("Authorization", "Bearer ${account.passwordOrToken}")
                    .delete().build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("OneDrive delete failed: ${resp.code}")
                }
            }
        }

    override suspend fun rename(path: String, newName: String): Result<FileItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val body = JSONObject().put("name", newName).toString().toRequestBody("application/json".toMediaType())
                val req = Request.Builder()
                    .url(itemEndpoint(path))
                    .header("Authorization", "Bearer ${account.passwordOrToken}")
                    .patch(body).build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("OneDrive rename failed: ${resp.code}")
                }
                val parent = path.substringBeforeLast('/', "")
                FileItem(name = newName, path = "$parent/$newName", isDirectory = false, providerId = providerId)
            }
        }

    override suspend fun openInputStream(path: String): Result<InputStream> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url("${itemEndpoint(path)}/content")
                    .header("Authorization", "Bearer ${account.passwordOrToken}")
                    .get().build()
                val resp = client.newCall(req).execute()
                if (!resp.isSuccessful) {
                    resp.close()
                    throw IllegalStateException("OneDrive download failed: ${resp.code}")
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
            val full = "${remoteParentPath.trimEnd('/')}/$fileName"
            val body = object : RequestBody() {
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
            val req = Request.Builder()
                .url("${itemEndpoint(full)}/content")
                .header("Authorization", "Bearer ${account.passwordOrToken}")
                .put(body).build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("OneDrive upload failed: ${resp.code}")
            }
            FileItem(
                name = fileName,
                path = full,
                isDirectory = false,
                size = size,
                lastModified = System.currentTimeMillis(),
                providerId = providerId
            )
        }
    }
}
