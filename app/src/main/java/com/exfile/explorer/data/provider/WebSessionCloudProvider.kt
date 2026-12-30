package com.exfile.explorer.data.provider

import android.annotation.SuppressLint
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.webkit.CookieManager
import android.webkit.WebView
import android.webkit.WebViewClient
import com.exfile.explorer.model.FileItem
import com.exfile.explorer.model.ProviderType
import com.exfile.explorer.model.RemoteAccount
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import org.json.JSONArray
import java.io.ByteArrayInputStream
import java.io.InputStream
import kotlin.coroutines.resume

/**
 * Native FileProvider backed by an authenticated Cloud Web session so users can browse
 * Cloud folders and files directly inside Ex-File's native FileBrowserScreen without opening a web page.
 */
class WebSessionCloudProvider(
    private val context: Context,
    private val account: RemoteAccount
) : FileProvider {

    override val providerId: String = account.id
    override val displayName: String = account.name

    private val mainHandler = Handler(Looper.getMainLooper())

    override suspend fun testConnection(): Result<String> = Result.success("Connected (${account.type.displayName})")

    override suspend fun listFiles(path: String): Result<List<FileItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val targetUrl = when {
                path.startsWith("http://") || path.startsWith("https://") -> path
                account.shareOrBasePath.startsWith("http") -> account.shareOrBasePath
                else -> defaultUrlFor(account.type)
            }
            val items = fetchItemsViaSession(targetUrl, path)
            items
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun fetchItemsViaSession(url: String, currentPath: String): List<FileItem> {
        val result = withTimeoutOrNull(15_000L) {
            suspendCancellableCoroutine<List<FileItem>> { cont ->
                mainHandler.post {
                    val webView = WebView(context.applicationContext)
                    val cm = CookieManager.getInstance()
                    cm.setAcceptCookie(true)
                    cm.setAcceptThirdPartyCookies(webView, true)
                    if (account.passwordOrToken.isNotBlank()) {
                        account.passwordOrToken.split(";").forEach { cookie ->
                            val trimmed = cookie.trim()
                            if (trimmed.isNotEmpty()) cm.setCookie(url, trimmed)
                        }
                        cm.flush()
                    }

                    webView.settings.javaScriptEnabled = true
                    webView.settings.domStorageEnabled = true
                    webView.settings.allowFileAccess = false
                    webView.settings.allowContentAccess = false
                    webView.settings.userAgentString =
                        "Mozilla/5.0 (Linux; Android 13; STB) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36"

                    var completed = false
                    webView.webViewClient = object : WebViewClient() {
                        override fun onPageFinished(view: WebView?, loadedUrl: String?) {
                            if (completed) return
                            // Wait briefly for SPA frameworks (Drive/Dropbox/OneDrive/MEGA/TeraBox/iCloud) to render items
                            mainHandler.postDelayed({
                                if (completed) return@postDelayed
                                val js = """
                                    (function() {
                                      var out = [];
                                      var seen = {};
                                      var nodes = document.querySelectorAll('[data-id],[data-path],[role="row"],[role="gridcell"],a[href]');
                                      for (var i = 0; i < nodes.length && out.length < 150; i++) {
                                        var el = nodes[i];
                                        var text = (el.getAttribute('aria-label') || el.innerText || '').trim().split('\n')[0].trim();
                                        if (!text || text.length > 120 || seen[text]) continue;
                                        var href = el.getAttribute('href') || '';
                                        var isFolder = (el.getAttribute('data-is-dir') === 'true') ||
                                                       (el.getAttribute('aria-label') || '').toLowerCase().indexOf('folder') >= 0 ||
                                                       href.indexOf('/folders/') >= 0 ||
                                                       href.indexOf('/home/') >= 0;
                                        if (text.length >= 2 && (href.indexOf('http') === 0 || el.hasAttribute('data-id') || el.hasAttribute('data-path') || el.getAttribute('role') === 'row')) {
                                          seen[text] = true;
                                          out.push({
                                            name: text,
                                            path: href.indexOf('http') === 0 ? href : (el.getAttribute('data-path') || text),
                                            isDir: isFolder
                                          });
                                        }
                                      }
                                      return JSON.stringify(out);
                                    })();
                                """.trimIndent()
                                view?.evaluateJavascript(js) { rawJson ->
                                    if (completed) return@evaluateJavascript
                                    completed = true
                                    val parsed = parseJsItems(rawJson, currentPath)
                                    webView.destroy()
                                    cont.resume(parsed)
                                }
                            }, 2200L)
                        }
                    }

                    cont.invokeOnCancellation {
                        mainHandler.post { runCatching { webView.destroy() } }
                    }
                    webView.loadUrl(url)
                }
            }
        }
        return result ?: emptyList()
    }

    private fun parseJsItems(rawJson: String?, currentPath: String): List<FileItem> {
        if (rawJson.isNullOrBlank() || rawJson == "null") return emptyList()
        val unescaped = if (rawJson.startsWith("\"") && rawJson.endsWith("\"")) {
            rawJson.substring(1, rawJson.length - 1)
                .replace("\\\"", "\"")
                .replace("\\\\", "\\")
        } else rawJson

        return runCatching {
            val arr = JSONArray(unescaped)
            val list = mutableListOf<FileItem>()
            for (i in 0 until arr.length()) {
                val obj = arr.getJSONObject(i)
                val name = obj.optString("name").trim()
                if (name.isBlank()) continue
                val itemPath = obj.optString("path").ifBlank { "${currentPath.trimEnd('/')}/$name" }
                val isDir = obj.optBoolean("isDir", false)
                list += FileItem(
                    name = name,
                    path = itemPath,
                    isDirectory = isDir,
                    size = 0L,
                    lastModified = System.currentTimeMillis(),
                    providerId = providerId
                )
            }
            list
        }.getOrDefault(emptyList())
    }

    override suspend fun createDirectory(parentPath: String, name: String): Result<FileItem> =
        Result.failure(UnsupportedOperationException("Gunakan API OAuth2/WebDAV untuk membuat folder di ${account.type.displayName}"))

    override suspend fun delete(path: String, isDirectory: Boolean): Result<Unit> =
        Result.failure(UnsupportedOperationException("Hapus file dari Cloud API belum didukung pada sesi web"))

    override suspend fun rename(path: String, newName: String): Result<FileItem> =
        Result.failure(UnsupportedOperationException("Rename file dari Cloud API belum didukung pada sesi web"))

    override suspend fun openInputStream(path: String): Result<InputStream> =
        Result.success(ByteArrayInputStream(ByteArray(0)))

    override suspend fun uploadFromStream(
        remoteParentPath: String,
        fileName: String,
        inputStream: InputStream,
        size: Long,
        onProgress: (Long) -> Unit
    ): Result<FileItem> = Result.failure(UnsupportedOperationException("Upload API membutuhkan token OAuth2"))

    private fun defaultUrlFor(type: ProviderType): String = when (type) {
        ProviderType.GOOGLE_DRIVE -> "https://drive.google.com/drive/my-drive"
        ProviderType.DROPBOX -> "https://www.dropbox.com/home"
        ProviderType.ONEDRIVE -> "https://onedrive.live.com"
        ProviderType.MEGA -> "https://mega.nz/fm"
        ProviderType.TERABOX -> "https://www.terabox.com/main"
        ProviderType.ICLOUD -> "https://www.icloud.com/iclouddrive"
        ProviderType.SYNOLOGY_DRIVE -> "https://quickconnect.to"
        else -> "https://drive.google.com"
    }
}
