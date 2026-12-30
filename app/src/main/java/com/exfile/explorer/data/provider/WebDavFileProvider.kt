package com.exfile.explorer.data.provider

import com.exfile.explorer.model.FileItem
import com.exfile.explorer.model.RemoteAccount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Credentials
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import okio.BufferedSink
import org.xmlpull.v1.XmlPullParser
import org.xmlpull.v1.XmlPullParserFactory
import java.io.InputStream
import java.io.StringReader
import java.net.URLDecoder
import java.text.SimpleDateFormat
import java.util.Locale
import java.util.TimeZone
import java.util.concurrent.TimeUnit

/**
 * Supports WebDAV, Synology WebDAV, Nextcloud, and ownCloud.
 */
class WebDavFileProvider(private val account: RemoteAccount) : FileProvider {
    override val providerId: String = account.id
    override val displayName: String = account.name

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()

    private val authHeader: String
        get() = Credentials.basic(account.username, account.passwordOrToken)

    private fun buildUrl(path: String): String {
        val scheme = if (account.useHttps) "https" else "http"
        val base = account.shareOrBasePath.trim('/')
        val cleanPath = path.trim('/')
        val combined = listOf(base, cleanPath).filter { it.isNotEmpty() }.joinToString("/")
        val portPart = if ((account.useHttps && account.port == 443) || (!account.useHttps && account.port == 80)) "" else ":${account.port}"
        return if (combined.isEmpty()) "$scheme://${account.host}$portPart/" else "$scheme://${account.host}$portPart/$combined"
    }

    override suspend fun testConnection(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val req = Request.Builder()
                .url(buildUrl("/"))
                .header("Authorization", authHeader)
                .header("Depth", "0")
                .method("PROPFIND", "".toRequestBody("application/xml".toMediaType()))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 207) {
                    throw IllegalStateException("WebDAV error ${resp.code}: ${resp.message}")
                }
                "Connected to WebDAV (${resp.code})"
            }
        }
    }

    override suspend fun listFiles(path: String): Result<List<FileItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val bodyXml = """
                <?xml version="1.0" encoding="utf-8" ?>
                <D:propfind xmlns:D="DAV:">
                  <D:prop>
                    <D:displayname/>
                    <D:getcontentlength/>
                    <D:getlastmodified/>
                    <D:resourcetype/>
                  </D:prop>
                </D:propfind>
            """.trimIndent()

            val targetUrl = buildUrl(path).let { if (it.endsWith("/")) it else "$it/" }
            val req = Request.Builder()
                .url(targetUrl)
                .header("Authorization", authHeader)
                .header("Depth", "1")
                .method("PROPFIND", bodyXml.toRequestBody("application/xml".toMediaType()))
                .build()

            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful && resp.code != 207) {
                    throw IllegalStateException("WebDAV PROPFIND failed: ${resp.code}")
                }
                val xml = resp.body?.string().orEmpty()
                parsePropfind(xml, path)
            }
        }
    }

    private fun parsePropfind(xml: String, requestPath: String): List<FileItem> {
        val items = mutableListOf<FileItem>()
        val factory = XmlPullParserFactory.newInstance().apply { isNamespaceAware = true }
        val parser = factory.newPullParser()
        parser.setInput(StringReader(xml))

        var href = ""
        var displayName = ""
        var contentLength = 0L
        var lastModified = 0L
        var isCollection = false
        var inResponse = false
        var currentTag = ""

        val dateFormat = SimpleDateFormat("EEE, dd MMM yyyy HH:mm:ss zzz", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("GMT")
        }

        var event = parser.eventType
        while (event != XmlPullParser.END_DOCUMENT) {
            when (event) {
                XmlPullParser.START_TAG -> {
                    currentTag = parser.name
                    if (currentTag == "response") {
                        inResponse = true
                        href = ""
                        displayName = ""
                        contentLength = 0L
                        lastModified = 0L
                        isCollection = false
                    } else if (inResponse && currentTag == "collection") {
                        isCollection = true
                    }
                }
                XmlPullParser.TEXT -> {
                    if (inResponse) {
                        val text = parser.text.trim()
                        when (currentTag) {
                            "href" -> href = text
                            "displayname" -> displayName = text
                            "getcontentlength" -> contentLength = text.toLongOrNull() ?: 0L
                            "getlastmodified" -> lastModified = runCatching { dateFormat.parse(text)?.time ?: 0L }.getOrDefault(0L)
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if (parser.name == "response" && inResponse) {
                        inResponse = false
                        val decodedHref = runCatching { URLDecoder.decode(href, "UTF-8") }.getOrDefault(href).trimEnd('/')
                        val name = displayName.ifBlank { decodedHref.substringAfterLast('/') }
                        val normalizedReq = requestPath.trim('/')
                        val normalizedHref = decodedHref.trim('/')
                        val base = account.shareOrBasePath.trim('/')
                        val relHref = if (base.isNotEmpty() && normalizedHref.startsWith(base)) {
                            normalizedHref.removePrefix(base).trim('/')
                        } else normalizedHref

                        if (name.isNotEmpty() && relHref != normalizedReq) {
                            val itemPath = if (normalizedReq.isEmpty()) "/$name" else "/$normalizedReq/$name"
                            items += FileItem(
                                name = name,
                                path = itemPath,
                                isDirectory = isCollection,
                                size = if (isCollection) 0L else contentLength,
                                lastModified = lastModified,
                                providerId = providerId,
                                isHidden = name.startsWith(".")
                            )
                        }
                    }
                    currentTag = ""
                }
            }
            event = parser.next()
        }
        return items
    }

    override suspend fun createDirectory(parentPath: String, name: String): Result<FileItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val fullPath = "${parentPath.trimEnd('/')}/$name"
                val req = Request.Builder()
                    .url(buildUrl(fullPath))
                    .header("Authorization", authHeader)
                    .method("MKCOL", null)
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("MKCOL failed: ${resp.code}")
                }
                FileItem(name = name, path = fullPath, isDirectory = true, providerId = providerId)
            }
        }

    override suspend fun delete(path: String, isDirectory: Boolean): Result<Unit> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url(buildUrl(path))
                    .header("Authorization", authHeader)
                    .delete()
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("DELETE failed: ${resp.code}")
                }
            }
        }

    override suspend fun rename(path: String, newName: String): Result<FileItem> =
        withContext(Dispatchers.IO) {
            runCatching {
                val parent = path.substringBeforeLast('/', "")
                val newPath = "$parent/$newName"
                val req = Request.Builder()
                    .url(buildUrl(path))
                    .header("Authorization", authHeader)
                    .header("Destination", buildUrl(newPath))
                    .header("Overwrite", "T")
                    .method("MOVE", null)
                    .build()
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) throw IllegalStateException("MOVE failed: ${resp.code}")
                }
                FileItem(name = newName, path = newPath, isDirectory = false, providerId = providerId)
            }
        }

    override suspend fun openInputStream(path: String): Result<InputStream> =
        withContext(Dispatchers.IO) {
            runCatching {
                val req = Request.Builder()
                    .url(buildUrl(path))
                    .header("Authorization", authHeader)
                    .get()
                    .build()
                val resp = client.newCall(req).execute()
                if (!resp.isSuccessful) {
                    resp.close()
                    throw IllegalStateException("WebDAV GET failed: ${resp.code}")
                }
                resp.body?.byteStream() ?: throw IllegalStateException("Empty response body")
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
            val fullPath = "${remoteParentPath.trimEnd('/')}/$fileName"
            val body = object : okhttp3.RequestBody() {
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
                .url(buildUrl(fullPath))
                .header("Authorization", authHeader)
                .put(body)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) throw IllegalStateException("WebDAV PUT failed: ${resp.code}")
            }
            FileItem(
                name = fileName,
                path = fullPath,
                isDirectory = false,
                size = size,
                lastModified = System.currentTimeMillis(),
                providerId = providerId
            )
        }
    }
}
