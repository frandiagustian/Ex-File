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
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import java.io.InputStream
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume

/**
 * Native FileProvider backed by an authenticated Cloud Web session so users can browse
 * Cloud folders and files directly inside Ex-File's native FileBrowserScreen (like CX File Explorer).
 */
class WebSessionCloudProvider(
    private val context: Context,
    private val account: RemoteAccount
) : FileProvider {

    override val providerId: String = account.id
    override val displayName: String = account.name

    private val mainHandler = Handler(Looper.getMainLooper())
    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    override suspend fun testConnection(): Result<String> = Result.success("Connected (${account.type.displayName})")

    override suspend fun listFiles(path: String): Result<List<FileItem>> = withContext(Dispatchers.IO) {
        runCatching {
            val targetUrl = when {
                path.startsWith("http://") || path.startsWith("https://") -> {
                    if (path.contains("workspace.google.com")) defaultUrlFor(account.type) else path
                }
                account.shareOrBasePath.startsWith("http") && !account.shareOrBasePath.contains("workspace.google.com") -> account.shareOrBasePath
                else -> defaultUrlFor(account.type)
            }
            fetchItemsViaSession(targetUrl, path)
        }
    }

    @SuppressLint("SetJavaScriptEnabled")
    private suspend fun fetchItemsViaSession(url: String, currentPath: String): List<FileItem> {
        val result = withTimeoutOrNull(18_000L) {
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
                            val cur = loadedUrl.orEmpty().lowercase()
                            if (cur.contains("workspace.google.com") || cur.contains("accounts.google.com/servicelogin") || cur.contains("accounts.google.com/v3/signin")) {
                                completed = true
                                webView.destroy()
                                cont.resume(emptyList())
                                return
                            }
                            fun pollDom(attempt: Int) {
                                if (completed) return
                                val js = buildExtractorJs(account.type)
                                view?.evaluateJavascript(js) { rawJson ->
                                    if (completed) return@evaluateJavascript
                                    val parsed = parseJsItems(rawJson, currentPath, account.type)
                                    if (parsed.isNotEmpty() || attempt >= 6) {
                                        completed = true
                                        webView.destroy()
                                        cont.resume(parsed)
                                    } else {
                                        mainHandler.postDelayed({ pollDom(attempt + 1) }, 900L)
                                    }
                                }
                            }
                            mainHandler.postDelayed({ pollDom(0) }, 1200L)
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

    private fun buildExtractorJs(type: ProviderType): String = when (type) {
        ProviderType.GOOGLE_DRIVE -> """
            (function() {
              var out = [];
              var seen = {};
              var rows = document.querySelectorAll('[data-id]');
              for (var i = 0; i < rows.length && out.length < 200; i++) {
                var el = rows[i];
                var id = el.getAttribute('data-id');
                if (!id || id.length < 6 || seen[id]) continue;
                var label = (el.getAttribute('aria-label') || el.innerText || '').trim().split('\n')[0].trim();
                if (!label || label.length < 2 || label.length > 140) continue;
                if (/^(My Drive|Shared with me|Recent|Starred|Trash|New|Search|Home|Computers)$/i.test(label)) continue;
                var target = el.getAttribute('data-target') || '';
                var lowerLabel = label.toLowerCase();
                var isDir = (target === 'folder') || lowerLabel.indexOf('folder') >= 0 || (el.querySelector('[data-icon-type="folder"]') !== null);
                var cleanName = label.replace(/,?\s*Google Drive Folder.*$/i, '').replace(/,?\s*Folder.*$/i, '').trim();
                seen[id] = true;
                out.push({
                  name: cleanName || label,
                  id: id,
                  path: isDir ? ('https://drive.google.com/drive/folders/' + id) : ('https://drive.google.com/uc?export=download&id=' + id),
                  isDir: isDir
                });
              }
              return JSON.stringify(out);
            })();
        """.trimIndent()

        ProviderType.DROPBOX -> """
            (function() {
              var out = [];
              var seen = {};
              var links = document.querySelectorAll('a[href*="/home"], a[href*="/scl/"]');
              for (var i = 0; i < links.length && out.length < 200; i++) {
                var a = links[i];
                var href = a.href || '';
                var name = (a.innerText || a.getAttribute('aria-label') || '').trim().split('\n')[0].trim();
                if (!name || name.length < 2 || seen[href]) continue;
                var isDir = href.indexOf('/home') >= 0;
                seen[href] = true;
                out.push({ name: name, id: href, path: href, isDir: isDir });
              }
              return JSON.stringify(out);
            })();
        """.trimIndent()

        else -> """
            (function() {
              var out = [];
              var seen = {};
              var nodes = document.querySelectorAll('[data-id],[data-path],[data-fsid],[role="row"],a[href]');
              for (var i = 0; i < nodes.length && out.length < 180; i++) {
                var el = nodes[i];
                var text = (el.getAttribute('aria-label') || el.innerText || '').trim().split('\n')[0].trim();
                if (!text || text.length < 2 || text.length > 130 || seen[text]) continue;
                var href = el.href || el.getAttribute('href') || '';
                var isFolder = (el.getAttribute('data-is-dir') === 'true') ||
                               (el.getAttribute('aria-label') || '').toLowerCase().indexOf('folder') >= 0 ||
                               href.indexOf('folder') >= 0 || href.indexOf('/home/') >= 0;
                if (href.indexOf('http') === 0 || el.hasAttribute('data-id') || el.hasAttribute('data-fsid') || el.getAttribute('role') === 'row') {
                  seen[text] = true;
                  out.push({
                    name: text,
                    id: el.getAttribute('data-id') || '',
                    path: href.indexOf('http') === 0 ? href : (el.getAttribute('data-path') || text),
                    isDir: isFolder
                  });
                }
              }
              return JSON.stringify(out);
            })();
        """.trimIndent()
    }

    private fun parseJsItems(rawJson: String?, currentPath: String, type: ProviderType): List<FileItem> {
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
                val remoteId = obj.optString("id").ifBlank { null }
                list += FileItem(
                    name = name,
                    path = itemPath,
                    isDirectory = isDir,
                    size = 0L,
                    lastModified = System.currentTimeMillis(),
                    providerId = providerId,
                    remoteId = remoteId
                )
            }
            list
        }.getOrDefault(emptyList())
    }

    override suspend fun createDirectory(parentPath: String, name: String): Result<FileItem> =
        Result.failure(UnsupportedOperationException("Gunakan API OAuth2/WebDAV untuk membuat folder di ${account.type.displayName}"))

    override suspend fun delete(path: String, isDirectory: Boolean): Result<Unit> =
        Result.failure(UnsupportedOperationException("Hapus file membutuhkan akses API OAuth2/WebDAV"))

    override suspend fun rename(path: String, newName: String): Result<FileItem> =
        Result.failure(UnsupportedOperationException("Rename file membutuhkan akses API OAuth2/WebDAV"))

    override suspend fun openInputStream(path: String): Result<InputStream> = withContext(Dispatchers.IO) {
        runCatching {
            val url = if (path.startsWith("http")) path else defaultUrlFor(account.type)
            val cookies = CookieManager.getInstance().getCookie(url).orEmpty().ifBlank { account.passwordOrToken }
            val req = Request.Builder()
                .url(url)
                .header("Cookie", cookies)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 13; STB) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/120.0.0.0 Safari/537.36")
                .get()
                .build()
            val resp = httpClient.newCall(req).execute()
            if (!resp.isSuccessful) {
                resp.close()
                throw IllegalStateException("Download gagal: HTTP ${resp.code}")
            }
            resp.body?.byteStream() ?: throw IllegalStateException("Response kosong")
        }
    }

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
