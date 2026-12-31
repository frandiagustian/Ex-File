package com.exfile.explorer.network

import android.content.Context
import android.os.Build
import android.provider.Settings
import com.exfile.explorer.BuildConfig
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

/**
 * Lightweight heartbeat reporter for the user's Home Dashboard (api/exfile.php / exfile_ping.php).
 */
object ExFilePing {
    private const val PING_URL = "https://extv.kantai.web.id/exfile_ping.php"

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .build()

    @Volatile
    var currentChannel: String = "Beranda"

    fun start(context: Context, scope: CoroutineScope) {
        val deviceId = Settings.Secure.getString(context.contentResolver, Settings.Secure.ANDROID_ID) ?: "exfile_dev"
        val model = URLEncoder.encode(Build.MODEL ?: "Android", "UTF-8")
        val version = URLEncoder.encode(BuildConfig.VERSION_NAME, "UTF-8")

        scope.launch(Dispatchers.IO) {
            while (isActive) {
                runCatching {
                    val ch = URLEncoder.encode(currentChannel, "UTF-8")
                    val url = "$PING_URL?id=$deviceId&model=$model&v=$version&ch=$ch"
                    client.newCall(Request.Builder().url(url).get().build()).execute().close()
                }
                delay(15_000L)
            }
        }
    }
}
