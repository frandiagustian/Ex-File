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
import java.security.SecureRandom
import java.security.cert.X509Certificate
import java.util.concurrent.TimeUnit
import javax.net.ssl.SSLContext
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager

/**
 * Synology NAS / Synology Drive (DSM File Station REST API) provider.
 * Supports LAN IPs, ZeroTier IPs (with self-signed HTTPS certs), and QuickConnect IDs.
 */
class SynologyDsmProvider(private val account: RemoteAccount) : FileProvider {
    override val providerId: String = account.id
    override val displayName: String = account.name

    private val client: OkHttpClient = buildNasHttpClient()

    @Volatile
    private var sid: String? = null

    @Volatile
    private var resolvedBaseUrl: String? = null

    private fun buildNasHttpClient(): OkHttpClient {
        val trustAll = arrayOf<TrustManager>(object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) {}
            override fun getAcceptedIssuers(): Array<X509Certificate> = arrayOf()
        })
        val sslContext = SSLContext.getInstance("TLS").apply {
            init(null, trustAll, SecureRandom())
        }
        return OkHttpClient.Builder()
            .sslSocketFactory(sslContext.socketFactory, trustAll[0] as X509TrustManager)
            .hostnameVerifier { _, _ -> true }
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    private fun cleanHost(): String {
        return account.host.trim()
            .removePrefix("https://")
            .removePrefix("http://")
            .substringBefore("/")
            .substringBefore(":")
    }

    private fun getBaseUrl(): String {
        resolvedBaseUrl?.let { return it }
        val rawHost = cleanHost()
        val scheme = if (account.useHttps) "https" else "http"

        // If user entered a QuickConnect ID (no dots, or *.quickconnect.to), resolve via Synology QuickConnect
        val isQuickConnect = !rawHost.contains('.') || rawHost.endsWith(".quickconnect.to", ignoreCase = true)
        if (isQuickConnect && rawHost.isNotBlank()) {
            val qcId = rawHost.substringBefore(".quickconnect.to")
            val resolved = resolveQuickConnect(qcId)
            if (resolved != null) {
                resolvedBaseUrl = "$resolved/webapi"
                return resolvedBaseUrl!!
            }
        }

        val url = "$scheme://$rawHost:${account.port}/webapi"
        resolvedBaseUrl = url
        return url
    }

    private fun resolveQuickConnect(qcId: String): String? {
        return runCatching {
            val payload = JSONObject().apply {
                put("version", 1)
                put("command", "get_server_info")
                put("stop_when_error", false)
                put("stop_when_success", false)
                put("id", "dsm_portal_https")
                put("serverID", qcId)
            }.toString()
            val req = Request.Builder()
                .url("https://global.quickconnect.to/Serv.php")
                .post(okhttp3.RequestBody.create("application/json".toMediaType(), payload))
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@runCatching null
                val json = JSONObject(resp.body?.string() ?: "{}")
                val server = json.optJSONObject("server") ?: return@runCatching null
                val env = json.optJSONObject("env")
                val relayRegion = env?.optString("relay_region").orEmpty()
                val extIp = server.optString("external", "")
                val port = server.optJSONObject("ddns_port")?.optInt("https", 5001) ?: account.port
                val ifaces = server.optJSONArray("interface")
                val lanIp = if (ifaces != null && ifaces.length() > 0) {
                    ifaces.getJSONObject(0).optString("ip", "")
                } else ""

                // Try LAN/ZeroTier IP first, then external IP, then QuickConnect relay
                val candidates = listOfNotNull(
                    lanIp.takeIf { it.isNotBlank() }?.let { "https://$it:${account.port}" },
                    extIp.takeIf { it.isNotBlank() }?.let { "https://$it:$port" },
                    if (relayRegion.isNotBlank()) "https://$qcId.$relayRegion.quickconnect.to" else null
                )
                for (c in candidates) {
                    val ping = runCatching {
                        client.newCall(Request.Builder().url("$c/webapi/query.cgi?api=SYNO.API.Info&version=1&method=query&query=SYNO.API.Auth").get().build()).execute().use { it.isSuccessful }
                    }.getOrDefault(false)
                    if (ping) return@runCatching c
                }
                candidates.firstOrNull()
            }
        }.getOrNull()
    }

    private fun enc(v: String): String = URLEncoder.encode(v, "UTF-8")

    private fun ensureSession(): String {
        sid?.let { return it }
        val baseUrl = getBaseUrl()
        val url = "$baseUrl/auth.cgi?api=SYNO.API.Auth&version=3&method=login" +
            "&account=${enc(account.username)}&passwd=${enc(account.passwordOrToken)}&session=FileStation&format=sid"
        val resp = try {
            client.newCall(Request.Builder().url(url).get().build()).execute()
        } catch (e: Exception) {
            // Auto-fallback between HTTPS and HTTP if TLS header fails (e.g. ZeroTier HTTP port 5000 with HTTPS enabled)
            val fallbackBase = if (baseUrl.startsWith("https://")) {
                baseUrl.replaceFirst("https://", "http://")
            } else {
                baseUrl.replaceFirst("http://", "https://")
            }
            resolvedBaseUrl = fallbackBase
            val fallbackUrl = "$fallbackBase/auth.cgi?api=SYNO.API.Auth&version=3&method=login" +
                "&account=${enc(account.username)}&passwd=${enc(account.passwordOrToken)}&session=FileStation&format=sid"
            client.newCall(Request.Builder().url(fallbackUrl).get().build()).execute()
        }
        resp.use { r ->
            val json = JSONObject(r.body?.string() ?: "{}")
            if (!json.optBoolean("success", false)) {
                val code = json.optJSONObject("error")?.optInt("code") ?: -1
                val msg = when (code) {
                    400 -> "Username atau password salah (400)"
                    401 -> "Akun dinonaktifkan (401)"
                    402 -> "Izin ditolak (402)"
                    403 -> "Membutuhkan kode OTP 2FA (403)"
                    else -> "Synology login gagal (error $code)"
                }
                throw IllegalStateException(msg)
            }
            val token = json.getJSONObject("data").getString("sid")
            sid = token
            return token
        }
    }

    override suspend fun testConnection(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            sid = null
            resolvedBaseUrl = null
            ensureSession()
            "Connected to Synology (${cleanHost()})"
        }
    }

    override suspend fun listFiles(path: String): Result<List<FileItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val token = ensureSession()
            val baseUrl = getBaseUrl()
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
                val baseUrl = getBaseUrl()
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
                val baseUrl = getBaseUrl()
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
                val baseUrl = getBaseUrl()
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
                val baseUrl = getBaseUrl()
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
            val baseUrl = getBaseUrl()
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
