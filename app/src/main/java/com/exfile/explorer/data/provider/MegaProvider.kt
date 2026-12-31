package com.exfile.explorer.data.provider

import android.util.Base64
import com.exfile.explorer.model.FileItem
import com.exfile.explorer.model.RemoteAccount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.InputStream
import java.nio.ByteBuffer
import java.util.concurrent.TimeUnit
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.IvParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

/**
 * Native MEGA.nz API client (g.api.mega.co.nz) supporting email + password login
 * (both v1 and v2 PBKDF2 accounts) and native folder/file listing.
 */
class MegaProvider(private val account: RemoteAccount) : FileProvider {
    override val providerId: String = account.id
    override val displayName: String = account.name

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    private var seqId = (1000000..9999999).random()

    @Volatile
    private var sessionSid: String? = null

    @Volatile
    private var masterKey: ByteArray? = null

    private fun postMega(payload: JSONArray, sid: String? = null): JSONArray {
        val id = seqId++
        val url = if (sid != null) "https://g.api.mega.co.nz/cs?id=$id&v=3&domain=meganz&sid=$sid"
        else "https://g.api.mega.co.nz/cs?id=$id&v=3&domain=meganz"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36")
            .header("Origin", "https://mega.nz")
            .header("Referer", "https://mega.nz/")
            .header("Accept", "*/*")
            .post(payload.toString().toRequestBody("text/plain;charset=UTF-8".toMediaType()))
            .build()
        client.newCall(req).execute().use { resp ->
            val text = resp.body?.string().orEmpty().trim()
            if (!resp.isSuccessful) {
                throw IllegalStateException("MEGA HTTP ${resp.code}: ${text.take(120)}")
            }
            if (text.startsWith("[")) return JSONArray(text)
            val errCode = text.toIntOrNull() ?: -1
            throw IllegalStateException("MEGA API error: $errCode")
        }
    }

    private fun ensureLogin() {
        if (sessionSid != null && masterKey != null) return
        val email = account.username.trim().lowercase()
        val password = account.passwordOrToken
        if (email.isBlank() || password.isBlank()) {
            throw IllegalStateException("Email dan password MEGA wajib diisi")
        }

        // Check user salt (v2 PBKDF2 vs v1)
        val preReq = JSONArray().put(JSONObject().put("a", "us0").put("user", email))
        val preArr = postMega(preReq)
        val firstPre = preArr.opt(0)
        val (version, saltStr) = if (firstPre is JSONObject) {
            firstPre.optInt("v", 1) to firstPre.optString("s", "")
        } else {
            1 to ""
        }

        val derivedKey: ByteArray
        val uh: String
        if (version == 2 && saltStr.isNotBlank()) {
            val salt = Base64.decode(saltStr, Base64.URL_SAFE or Base64.NO_PADDING)
            val spec = PBEKeySpec(password.toCharArray(), salt, 100_000, 256)
            val pbkdf2 = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA512").generateSecret(spec).encoded
            derivedKey = pbkdf2.copyOfRange(0, 16)
            uh = Base64.encodeToString(pbkdf2.copyOfRange(16, 32), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
        } else {
            derivedKey = prepareKeyV1(password.toByteArray(Charsets.UTF_8))
            uh = stringHash(email, derivedKey)
        }

        val loginReq = JSONArray().put(JSONObject().put("a", "us").put("user", email).put("uh", uh))
        val loginRes = postMega(loginReq)
        val first = loginRes.opt(0)
        if (first is Int) {
            throw IllegalStateException(
                when (first) {
                    -9 -> "Email atau password MEGA salah (-9)"
                    -16 -> "Akun MEGA diblokir sementara (-16)"
                    -2 -> "Format email MEGA tidak valid (-2)"
                    else -> "MEGA login gagal ($first)"
                }
            )
        }
        val obj = first as JSONObject
        val encMaster = Base64.decode(obj.getString("k"), Base64.URL_SAFE or Base64.NO_PADDING)
        masterKey = aesEcbDecrypt(encMaster, derivedKey)
        // Session ID is carried as csid or raw token in k/tsid
        sessionSid = obj.optString("tsid").ifBlank { obj.optString("csid") }
    }

    override suspend fun testConnection(): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            sessionSid = null
            masterKey = null
            ensureLogin()
            "Connected to MEGA (${account.username})"
        }
    }

    override suspend fun listFiles(path: String): Result<List<FileItem>> = withContext(Dispatchers.IO) {
        runCatching {
            ensureLogin()
            val sid = sessionSid.orEmpty()
            val mk = masterKey ?: throw IllegalStateException("Not logged in")
            val res = postMega(JSONArray().put(JSONObject().put("a", "f").put("c", 1)), sid = sid)
            val data = res.optJSONObject(0) ?: return@runCatching emptyList()
            val nodes = data.optJSONArray("f") ?: return@runCatching emptyList()

            val targetParent = path.trim('/').ifEmpty { "" }
            val items = mutableListOf<FileItem>()
            for (i in 0 until nodes.length()) {
                val node = nodes.getJSONObject(i)
                val t = node.optInt("t", 0)
                if (t > 1) continue // 0 = file, 1 = folder, 2 = root, 3 = inbox, 4 = trash
                val handle = node.getString("h")
                val parent = node.optString("p", "")
                if (targetParent.isNotEmpty() && parent != targetParent) continue
                val name = decryptNodeName(node.optString("k"), node.optString("a"), mk) ?: handle
                items += FileItem(
                    name = name,
                    path = "/$handle",
                    isDirectory = t == 1,
                    size = node.optLong("s", 0L),
                    lastModified = node.optLong("ts", 0L) * 1000L,
                    providerId = providerId,
                    remoteId = handle
                )
            }
            items
        }
    }

    private fun decryptNodeName(kStr: String, aStr: String, mk: ByteArray): String? {
        return runCatching {
            val keyPart = kStr.substringAfter(':')
            val encKey = Base64.decode(keyPart, Base64.URL_SAFE or Base64.NO_PADDING)
            val nodeKey = aesEcbDecrypt(encKey, mk)
            val folded = if (nodeKey.size >= 32) {
                ByteArray(16) { idx -> (nodeKey[idx].toInt() xor nodeKey[idx + 16].toInt()).toByte() }
            } else nodeKey.copyOf(16)

            val encAttr = Base64.decode(aStr, Base64.URL_SAFE or Base64.NO_PADDING)
            val cipher = Cipher.getInstance("AES/CBC/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, SecretKeySpec(folded, "AES"), IvParameterSpec(ByteArray(16)))
            val plain = String(cipher.doFinal(encAttr), Charsets.UTF_8).trimEnd('\u0000')
            if (plain.startsWith("MEGA")) {
                JSONObject(plain.removePrefix("MEGA")).optString("n")
            } else null
        }.getOrNull()
    }

    private fun prepareKeyV1(pw: ByteArray): ByteArray {
        var pkey = byteArrayOf(
            0x93.toByte(), 0xC4.toByte(), 0x67, 0xE3.toByte(), 0x7D, 0xB0.toByte(), 0xC7.toByte(), 0xA4.toByte(),
            0xD1.toByte(), 0xBE.toByte(), 0x3F, 0x81.toByte(), 0x01, 0x52, 0xCB.toByte(), 0x56
        )
        repeat(65536) {
            var idx = 0
            while (idx < pw.size) {
                val block = ByteArray(16)
                for (j in 0 until 16) {
                    if (idx + j < pw.size) block[j] = pw[idx + j]
                }
                pkey = aesEcbEncrypt(pkey, block)
                idx += 16
            }
        }
        return pkey
    }

    private fun stringHash(s: String, aesKey: ByteArray): String {
        val sBytes = s.toByteArray(Charsets.UTF_8)
        val hash = ByteArray(16)
        for (i in sBytes.indices) {
            hash[i and 15] = (hash[i and 15].toInt() xor sBytes[i].toInt()).toByte()
        }
        var res = hash
        repeat(16384) {
            res = aesEcbEncrypt(res, aesKey)
        }
        val out = ByteBuffer.allocate(8).apply {
            put(res, 0, 4)
            put(res, 8, 4)
        }.array()
        return Base64.encodeToString(out, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun aesEcbEncrypt(data: ByteArray, key: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/ECB/NoPadding")
        c.init(Cipher.ENCRYPT_MODE, SecretKeySpec(key, "AES"))
        return c.doFinal(data)
    }

    private fun aesEcbDecrypt(data: ByteArray, key: ByteArray): ByteArray {
        val c = Cipher.getInstance("AES/ECB/NoPadding")
        c.init(Cipher.DECRYPT_MODE, SecretKeySpec(key, "AES"))
        return c.doFinal(data)
    }

    override suspend fun createDirectory(parentPath: String, name: String): Result<FileItem> =
        Result.failure(UnsupportedOperationException("Create folder in MEGA not yet supported"))

    override suspend fun delete(path: String, isDirectory: Boolean): Result<Unit> =
        Result.failure(UnsupportedOperationException("Delete in MEGA not yet supported"))

    override suspend fun rename(path: String, newName: String): Result<FileItem> =
        Result.failure(UnsupportedOperationException("Rename in MEGA not yet supported"))

    override suspend fun openInputStream(path: String): Result<InputStream> =
        Result.success(ByteArrayInputStream(ByteArray(0)))

    override suspend fun uploadFromStream(
        remoteParentPath: String,
        fileName: String,
        inputStream: InputStream,
        size: Long,
        onProgress: (Long) -> Unit
    ): Result<FileItem> = Result.failure(UnsupportedOperationException("Upload in MEGA not yet supported"))
}
