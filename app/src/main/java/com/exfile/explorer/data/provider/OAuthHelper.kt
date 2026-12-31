package com.exfile.explorer.data.provider

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import com.exfile.explorer.BuildConfig
import com.exfile.explorer.model.ProviderType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.net.InetAddress
import java.net.ServerSocket
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

data class PendingOAuthRequest(
    val type: ProviderType,
    val displayName: String,
    val clientId: String,
    val clientSecret: String,
    val redirectUri: String,
    val codeVerifier: String
)

data class OAuthTokenResult(
    val accessToken: String,
    val refreshToken: String
)

/**
 * Handles OAuth2 PKCE browser login + loopback/deep-link token exchange for Google Drive, Dropbox, and OneDrive.
 */
object OAuthHelper {
    const val REDIRECT_URI = "exfile://oauth2callback"

    // Injected from gitignored oauth.properties via BuildConfig
    val DEFAULT_GOOGLE_CLIENT_ID: String get() = BuildConfig.GOOGLE_CLIENT_ID
    val DEFAULT_GOOGLE_CLIENT_SECRET: String get() = BuildConfig.GOOGLE_CLIENT_SECRET

    val DEFAULT_DROPBOX_CLIENT_ID: String get() = BuildConfig.DROPBOX_CLIENT_ID
    val DEFAULT_DROPBOX_CLIENT_SECRET: String get() = BuildConfig.DROPBOX_CLIENT_SECRET
    const val DEFAULT_ONEDRIVE_CLIENT_ID = ""

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    @Volatile
    var pendingRequest: PendingOAuthRequest? = null

    /**
     * Starts Google Drive OAuth2 using a localhost loopback ServerSocket so Desktop OAuth clients
     * redirect seamlessly back to the app without requiring a custom scheme.
     */
    suspend fun launchGoogleLoopbackLogin(
        context: Context,
        displayName: String,
        onCodeReceived: (code: String, req: PendingOAuthRequest) -> Unit,
        onError: (String) -> Unit
    ) = launchOAuthLoopbackLogin(
        context = context,
        type = ProviderType.GOOGLE_DRIVE,
        displayName = displayName,
        clientId = DEFAULT_GOOGLE_CLIENT_ID,
        clientSecret = DEFAULT_GOOGLE_CLIENT_SECRET,
        onCodeReceived = onCodeReceived,
        onError = onError
    )

    suspend fun launchOAuthLoopbackLogin(
        context: Context,
        type: ProviderType,
        displayName: String,
        clientId: String,
        clientSecret: String = "",
        onCodeReceived: (code: String, req: PendingOAuthRequest) -> Unit,
        onError: (String) -> Unit
    ) = withContext(Dispatchers.IO) {
        var server: ServerSocket? = null
        try {
            server = ServerSocket(0, 1, InetAddress.getByName("127.0.0.1"))
            server.soTimeout = 180_000
            val port = server.localPort
            val loopbackUri = "http://127.0.0.1:$port"
            val verifier = generateCodeVerifier()
            val challenge = generateCodeChallenge(verifier)
            val req = PendingOAuthRequest(
                type = type,
                displayName = displayName,
                clientId = clientId.trim(),
                clientSecret = clientSecret.trim(),
                redirectUri = loopbackUri,
                codeVerifier = verifier
            )
            pendingRequest = req

            val authUri = when (type) {
                ProviderType.GOOGLE_DRIVE -> Uri.parse("https://accounts.google.com/o/oauth2/v2/auth").buildUpon()
                    .appendQueryParameter("client_id", req.clientId)
                    .appendQueryParameter("redirect_uri", loopbackUri)
                    .appendQueryParameter("response_type", "code")
                    .appendQueryParameter("scope", "https://www.googleapis.com/auth/drive")
                    .appendQueryParameter("access_type", "offline")
                    .appendQueryParameter("prompt", "consent")
                    .appendQueryParameter("code_challenge", challenge)
                    .appendQueryParameter("code_challenge_method", "S256")
                    .build()

                ProviderType.DROPBOX -> Uri.parse("https://www.dropbox.com/oauth2/authorize").buildUpon()
                    .appendQueryParameter("client_id", req.clientId)
                    .appendQueryParameter("redirect_uri", loopbackUri)
                    .appendQueryParameter("response_type", "code")
                    .appendQueryParameter("token_access_type", "offline")
                    .appendQueryParameter("code_challenge", challenge)
                    .appendQueryParameter("code_challenge_method", "S256")
                    .build()

                ProviderType.ONEDRIVE -> Uri.parse("https://login.microsoftonline.com/common/oauth2/v2.0/authorize").buildUpon()
                    .appendQueryParameter("client_id", req.clientId)
                    .appendQueryParameter("redirect_uri", loopbackUri)
                    .appendQueryParameter("response_type", "code")
                    .appendQueryParameter("scope", "Files.ReadWrite.All offline_access User.Read")
                    .appendQueryParameter("code_challenge", challenge)
                    .appendQueryParameter("code_challenge_method", "S256")
                    .build()

                else -> throw IllegalArgumentException("Unsupported OAuth provider")
            }

            withContext(Dispatchers.Main) {
                context.startActivity(Intent(Intent.ACTION_VIEW, authUri).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            }

            val socket = server.accept()
            socket.soTimeout = 10_000
            val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
            val requestLine = reader.readLine().orEmpty()
            val pathPart = requestLine.split(" ").getOrNull(1).orEmpty()
            val parsedUri = Uri.parse("http://127.0.0.1$pathPart")
            val code = parsedUri.getQueryParameter("code")
            val error = parsedUri.getQueryParameter("error")

            val html = if (!code.isNullOrBlank()) {
                "<html><body style='font-family:sans-serif;text-align:center;padding:40px;background:#0f172a;color:#e2e8f0;'>" +
                    "<h2 style='color:#38bdf8;'>Login Google Drive Berhasil!</h2>" +
                    "<p>Anda bisa kembali ke aplikasi <b>Ex-File</b> sekarang.</p>" +
                    "</body></html>"
            } else {
                "<html><body style='font-family:sans-serif;text-align:center;padding:40px;background:#0f172a;color:#f87171;'>" +
                    "<h2>Login Dibatalkan</h2><p>${error ?: "Tidak ada kode otorisasi."}</p></body></html>"
            }

            val out = socket.getOutputStream()
            val response = "HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nConnection: close\r\n\r\n$html"
            out.write(response.toByteArray(Charsets.UTF_8))
            out.flush()
            runCatching { socket.close() }

            if (!code.isNullOrBlank()) {
                onCodeReceived(code, req)
            } else {
                onError(error ?: "Login dibatalkan")
            }
        } catch (e: Exception) {
            onError(e.message ?: "Gagal memulai login Google")
        } finally {
            runCatching { server?.close() }
        }
    }

    fun launchBrowserLogin(
        context: Context,
        type: ProviderType,
        displayName: String,
        clientId: String,
        clientSecret: String = ""
    ) {
        val verifier = generateCodeVerifier()
        val challenge = generateCodeChallenge(verifier)
        pendingRequest = PendingOAuthRequest(type, displayName, clientId.trim(), clientSecret.trim(), REDIRECT_URI, verifier)

        val authUri = when (type) {
            ProviderType.GOOGLE_DRIVE -> Uri.parse("https://accounts.google.com/o/oauth2/v2/auth").buildUpon()
                .appendQueryParameter("client_id", clientId.trim())
                .appendQueryParameter("redirect_uri", REDIRECT_URI)
                .appendQueryParameter("response_type", "code")
                .appendQueryParameter("scope", "https://www.googleapis.com/auth/drive")
                .appendQueryParameter("access_type", "offline")
                .appendQueryParameter("prompt", "consent")
                .appendQueryParameter("code_challenge", challenge)
                .appendQueryParameter("code_challenge_method", "S256")
                .build()

            ProviderType.DROPBOX -> Uri.parse("https://www.dropbox.com/oauth2/authorize").buildUpon()
                .appendQueryParameter("client_id", clientId.trim())
                .appendQueryParameter("redirect_uri", REDIRECT_URI)
                .appendQueryParameter("response_type", "code")
                .appendQueryParameter("token_access_type", "offline")
                .appendQueryParameter("code_challenge", challenge)
                .appendQueryParameter("code_challenge_method", "S256")
                .build()

            ProviderType.ONEDRIVE -> Uri.parse("https://login.microsoftonline.com/common/oauth2/v2.0/authorize").buildUpon()
                .appendQueryParameter("client_id", clientId.trim())
                .appendQueryParameter("redirect_uri", REDIRECT_URI)
                .appendQueryParameter("response_type", "code")
                .appendQueryParameter("scope", "Files.ReadWrite.All offline_access User.Read")
                .appendQueryParameter("code_challenge", challenge)
                .appendQueryParameter("code_challenge_method", "S256")
                .build()

            else -> return
        }

        val intent = Intent(Intent.ACTION_VIEW, authUri).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.startActivity(intent)
    }

    suspend fun exchangeCodeForToken(code: String, req: PendingOAuthRequest): Result<OAuthTokenResult> =
        withContext(Dispatchers.IO) {
            runCatching {
                val tokenUrl = when (req.type) {
                    ProviderType.GOOGLE_DRIVE -> "https://oauth2.googleapis.com/token"
                    ProviderType.DROPBOX -> "https://api.dropboxapi.com/oauth2/token"
                    ProviderType.ONEDRIVE -> "https://login.microsoftonline.com/common/oauth2/v2.0/token"
                    else -> throw IllegalArgumentException("Unsupported OAuth provider")
                }

                val form = FormBody.Builder()
                    .add("client_id", req.clientId)
                    .add("code", code)
                    .add("redirect_uri", req.redirectUri)
                    .add("grant_type", "authorization_code")
                    .add("code_verifier", req.codeVerifier)
                if (req.clientSecret.isNotBlank()) {
                    form.add("client_secret", req.clientSecret)
                }

                val httpReq = Request.Builder().url(tokenUrl).post(form.build()).build()
                client.newCall(httpReq).execute().use { resp ->
                    val json = JSONObject(resp.body?.string() ?: "{}")
                    if (!resp.isSuccessful) {
                        val errDesc = json.optString("error_description", json.optString("error", "HTTP ${resp.code}"))
                        throw IllegalStateException("OAuth error: $errDesc")
                    }
                    OAuthTokenResult(
                        accessToken = json.getString("access_token"),
                        refreshToken = json.optString("refresh_token", "")
                    )
                }
            }
        }

    private fun generateCodeVerifier(): String {
        val bytes = ByteArray(32)
        SecureRandom().nextBytes(bytes)
        return Base64.encodeToString(bytes, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }

    private fun generateCodeChallenge(verifier: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray(Charsets.US_ASCII))
        return Base64.encodeToString(digest, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)
    }
}
