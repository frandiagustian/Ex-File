package com.exfile.explorer.ui.screens

import android.annotation.SuppressLint
import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import android.webkit.CookieManager
import android.webkit.URLUtil
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.exfile.explorer.model.ProviderType
import com.exfile.explorer.ui.ExplorerViewModel
import com.exfile.explorer.ui.components.ProviderBrandIcon

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun CloudWebScreen(vm: ExplorerViewModel) {
    val cloudType by vm.activeCloudWebType.collectAsState()
    val startUrl by vm.activeCloudWebUrl.collectAsState()
    val isLoginMode by vm.isCloudWebLoginMode.collectAsState()
    val context = LocalContext.current

    var currentUrl by remember(startUrl) { mutableStateOf(startUrl) }
    var isLoading by remember { mutableStateOf(true) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var filePathCallback by remember { mutableStateOf<android.webkit.ValueCallback<Array<Uri>>?>(null) }

    val fileChooserLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        filePathCallback?.onReceiveValue(uris.toTypedArray())
        filePathCallback = null
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = {
                val wv = webViewRef
                if (wv != null && wv.canGoBack()) wv.goBack() else vm.navigateBack()
            }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            ProviderBrandIcon(type = cloudType, size = 26.dp)
            Spacer(Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    cloudType?.displayName ?: "Cloud Web",
                    fontWeight = FontWeight.Bold,
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    if (isLoginMode) "Silakan login dengan akun Anda" else currentUrl,
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1
                )
            }
            if (isLoginMode && cloudType != null) {
                Button(onClick = {
                    val cookies = CookieManager.getInstance().getCookie(currentUrl).orEmpty()
                    vm.saveCloudWebAccount(cloudType!!, currentUrl, cookies)
                }) {
                    Icon(Icons.Default.Check, contentDescription = null)
                    Spacer(Modifier.width(4.dp))
                    Text("Simpan & Buka Folder")
                }
            }
            IconButton(onClick = { webViewRef?.reload() }) {
                Icon(Icons.Default.Refresh, contentDescription = "Reload")
            }
        }

        if (isLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        AndroidView(
            factory = { ctx ->
                WebView(ctx).apply {
                    webViewRef = this
                    val cm = CookieManager.getInstance()
                    cm.setAcceptCookie(true)
                    cm.setAcceptThirdPartyCookies(this, true)

                    settings.javaScriptEnabled = true
                    settings.domStorageEnabled = true
                    settings.databaseEnabled = true
                    settings.allowFileAccess = false
                    settings.allowContentAccess = false
                    settings.javaScriptCanOpenWindowsAutomatically = true
                    settings.setSupportMultipleWindows(false)
                    settings.loadWithOverviewMode = true
                    settings.useWideViewPort = true
                    settings.builtInZoomControls = true
                    settings.displayZoomControls = false
                    // Desktop Chrome UA so iCloud, TeraBox, Dropbox, and OneDrive render properly
                    settings.userAgentString =
                        "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

                    webViewClient = object : WebViewClient() {
                        override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                            val scheme = request?.url?.scheme?.lowercase() ?: return true
                            return scheme != "https" && scheme != "http"
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: android.webkit.WebResourceError?
                        ) {
                            if (request?.isForMainFrame == true && cloudType == ProviderType.TERABOX) {
                                val failedUrl = request.url.toString()
                                if (failedUrl.contains("terabox.com")) {
                                    view?.loadUrl("https://www.1024tera.com/")
                                }
                            }
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: android.graphics.Bitmap?) {
                            isLoading = true
                            if (url != null) currentUrl = url
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            isLoading = false
                            if (url != null) {
                                currentUrl = url
                                CookieManager.getInstance().flush()
                                if (isLoginMode && cloudType != null && isLoggedInUrl(cloudType!!, url)) {
                                    val cookies = CookieManager.getInstance().getCookie(url).orEmpty()
                                    vm.saveCloudWebAccount(cloudType!!, url, cookies)
                                }
                            }
                        }
                    }

                    webChromeClient = object : WebChromeClient() {
                        override fun onShowFileChooser(
                            webView: WebView?,
                            callback: android.webkit.ValueCallback<Array<Uri>>?,
                            params: FileChooserParams?
                        ): Boolean {
                            filePathCallback?.onReceiveValue(null)
                            filePathCallback = callback
                            fileChooserLauncher.launch(arrayOf("*/*"))
                            return true
                        }
                    }

                    setDownloadListener { url, userAgent, contentDisposition, mimeType, _ ->
                        runCatching {
                            val fileName = URLUtil.guessFileName(url, contentDisposition, mimeType)
                            val req = DownloadManager.Request(Uri.parse(url)).apply {
                                setMimeType(mimeType)
                                addRequestHeader("Cookie", CookieManager.getInstance().getCookie(url))
                                addRequestHeader("User-Agent", userAgent)
                                setTitle(fileName)
                                setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
                                setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
                            }
                            val dm = ctx.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
                            dm.enqueue(req)
                            vm.notifyMessage("Mengunduh $fileName ke Downloads")
                        }
                    }

                    loadUrl(startUrl)
                }
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}

fun cloudLoginUrlFor(type: ProviderType): String = when (type) {
    ProviderType.GOOGLE_DRIVE -> "https://accounts.google.com/ServiceLogin?service=wise&continue=https%3A%2F%2Fdrive.google.com%2Fdrive%2Fmy-drive"
    ProviderType.DROPBOX -> "https://www.dropbox.com/login"
    ProviderType.ONEDRIVE -> "https://login.live.com/login.srf?wa=wsignin1.0&wreply=https%3A%2F%2Fonedrive.live.com"
    ProviderType.MEGA -> "https://mega.nz/login"
    ProviderType.TERABOX -> "https://www.terabox.com/"
    ProviderType.ICLOUD -> "https://www.icloud.com/"
    ProviderType.SYNOLOGY_DRIVE -> "https://quickconnect.to"
    else -> "https://www.google.com"
}

private fun isLoggedInUrl(type: ProviderType, url: String): Boolean {
    val u = url.lowercase()
    return when (type) {
        ProviderType.GOOGLE_DRIVE -> u.startsWith("https://drive.google.com/drive/")
        ProviderType.DROPBOX -> u.startsWith("https://www.dropbox.com/home")
        ProviderType.ONEDRIVE -> u.startsWith("https://onedrive.live.com/") && !u.contains("login")
        ProviderType.MEGA -> u.startsWith("https://mega.nz/fm")
        ProviderType.TERABOX -> u.startsWith("https://www.terabox.com/main")
        else -> false
    }
}
