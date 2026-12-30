package com.exfile.explorer.data.provider

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Base64
import com.exfile.explorer.model.ProviderType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.security.MessageDigest
import java.security.SecureRandom
import java.util.concurrent.TimeUnit

data class PendingOAuthRequest(
    val type: ProviderType,
    val displayName: String,
    val clientId: String,
    val codeVerifier: String
)

data class OAuthTokenResult(
    val accessToken: String,
    val refreshToken: String
)

/**
 * Handles OAuth2 PKCE browser login + callback token exchange for Google Drive, Dropbox, and OneDrive.
 */
object OAuthHelper {
    const val REDIRECT_URI = "exfile://oauth2callback"

    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(30, TimeUnit.SECONDS)
        .build()

    @Volatile
    var pendingRequest: PendingOAuthRequest? = null

    fun launchBrowserLogin(
        context: Context,
        type: ProviderType,
        displayName: String,
        clientId: String
    ) {
        val verifier = generateCodeVerifier()
        val challenge = generateCodeChallenge(verifier)
        pendingRequest = PendingOAuthRequest(type, displayName, clientId.trim(), verifier)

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

                val body = FormBody.Builder()
                    .add("client_id", req.clientId)
                    .add("code", code)
                    .add("redirect_uri", REDIRECT_URI)
                    .add("grant_type", "authorization_code")
                    .add("code_verifier", req.codeVerifier)
                    .build()

                val httpReq = Request.Builder().url(tokenUrl).post(body).build()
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
