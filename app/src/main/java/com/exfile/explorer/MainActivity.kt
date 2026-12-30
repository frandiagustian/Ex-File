package com.exfile.explorer

import android.Manifest
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Brightness4
import androidx.compose.material.icons.filled.Brightness7
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.exfile.explorer.ui.ExplorerViewModel
import com.exfile.explorer.ui.MainTab
import com.exfile.explorer.ui.SubScreen
import com.exfile.explorer.ui.screens.AddRemoteAccountDialog
import com.exfile.explorer.ui.screens.AppManagerScreen
import com.exfile.explorer.ui.screens.CloudWebScreen
import com.exfile.explorer.ui.screens.FileBrowserScreen
import com.exfile.explorer.ui.screens.ImageViewerScreen
import com.exfile.explorer.ui.screens.LibraryTabScreen
import com.exfile.explorer.ui.screens.LocalTabScreen
import com.exfile.explorer.ui.screens.MediaPlayerScreen
import com.exfile.explorer.ui.screens.NetworkTabScreen
import com.exfile.explorer.ui.screens.RecycleBinScreen
import com.exfile.explorer.ui.screens.StorageAnalyzerScreen
import com.exfile.explorer.ui.screens.SyncManagerScreen
import com.exfile.explorer.ui.screens.TextEditorScreen
import com.exfile.explorer.ui.theme.CxColors
import com.exfile.explorer.ui.theme.ExFileTheme

class MainActivity : ComponentActivity() {
    private val vm: ExplorerViewModel by viewModels()

    private val permLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        vm.refreshVolumes()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        requestStoragePermissions()
        intent?.data?.let { vm.handleOAuthRedirect(it) }

        setContent {
            val darkTheme by vm.darkTheme.collectAsState()
            ExFileTheme(darkTheme = darkTheme) {
                ExFileRoot(vm = vm)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intent.data?.let { vm.handleOAuthRedirect(it) }
    }

    private fun requestStoragePermissions() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            if (!Environment.isExternalStorageManager()) {
                val launched = runCatching {
                    startActivity(
                        Intent(
                            Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                            Uri.parse("package:$packageName")
                        )
                    )
                    true
                }.getOrDefault(false)
                if (!launched) {
                    runCatching {
                        startActivity(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
                    }
                }
            }
        } else {
            permLauncher.launch(
                arrayOf(
                    Manifest.permission.READ_EXTERNAL_STORAGE,
                    Manifest.permission.WRITE_EXTERNAL_STORAGE
                )
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExFileRoot(vm: ExplorerViewModel) {
    val currentTab by vm.currentTab.collectAsState()
    val subScreen by vm.subScreen.collectAsState()
    val darkTheme by vm.darkTheme.collectAsState()
    val statusMsg by vm.statusMessage.collectAsState()
    val snackbarHostState = remember { SnackbarHostState() }
    var showAddRemote by remember { mutableStateOf(false) }

    BackHandler(enabled = subScreen != SubScreen.NONE) {
        vm.navigateBack()
    }

    LaunchedEffect(statusMsg) {
        statusMsg?.let {
            snackbarHostState.showSnackbar(it)
            vm.clearStatusMessage()
        }
    }

    Scaffold(
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            if (subScreen == SubScreen.NONE) {
                Column {
                    TopAppBar(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Image(
                                    painter = painterResource(id = R.drawable.ic_app_logo),
                                    contentDescription = "Ex-File Logo",
                                    contentScale = ContentScale.FillHeight,
                                    modifier = Modifier.height(52.dp)
                                )
                            }
                        },
                        actions = {
                            IconButton(onClick = { vm.toggleTheme() }) {
                                Icon(
                                    if (darkTheme) Icons.Default.Brightness7 else Icons.Default.Brightness4,
                                    contentDescription = "Toggle Theme"
                                )
                            }
                            IconButton(onClick = { vm.openUpdateDialog() }) {
                                Icon(
                                    Icons.Default.SystemUpdate,
                                    contentDescription = "Check Update"
                                )
                            }
                        }
                    )
                    TabRow(selectedTabIndex = currentTab.ordinal) {
                        MainTab.entries.forEach { tab ->
                            Tab(
                                selected = currentTab == tab,
                                onClick = { vm.selectTab(tab) },
                                text = {
                                    Text(
                                        tab.title,
                                        fontWeight = if (currentTab == tab) FontWeight.Bold else FontWeight.Normal
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            when (subScreen) {
                SubScreen.NONE -> {
                    when (currentTab) {
                        MainTab.LOCAL -> LocalTabScreen(vm)
                        MainTab.LIBRARY -> LibraryTabScreen(vm)
                        MainTab.NETWORK -> NetworkTabScreen(vm) { showAddRemote = true }
                    }
                }
                SubScreen.FILE_BROWSER -> FileBrowserScreen(vm)
                SubScreen.STORAGE_ANALYZER -> StorageAnalyzerScreen(vm)
                SubScreen.RECYCLE_BIN -> RecycleBinScreen(vm)
                SubScreen.APP_MANAGER -> AppManagerScreen(vm)
                SubScreen.SYNC_MANAGER -> SyncManagerScreen(vm)
                SubScreen.CLOUD_WEB -> CloudWebScreen(vm)
                SubScreen.IMAGE_VIEWER -> ImageViewerScreen(vm)
                SubScreen.MEDIA_PLAYER -> MediaPlayerScreen(vm)
                SubScreen.TEXT_EDITOR -> TextEditorScreen(vm)
            }
        }
    }

    if (showAddRemote) {
        AddRemoteAccountDialog(
            vm = vm,
            onDismiss = { showAddRemote = false },
            onSave = { name, type, host, port, user, pass, share, https ->
                vm.saveRemoteAccount(name, type, host, port, user, pass, share, https)
            }
        )
    }

    val showUpdateDialog by vm.showUpdateDialog.collectAsState()
    val updateInfo by vm.updateInfo.collectAsState()
    val isCheckingUpdate by vm.isCheckingUpdate.collectAsState()
    val updateProgress by vm.updateDownloadProgress.collectAsState()
    val githubRepo by vm.githubRepo.collectAsState()

    if (showUpdateDialog) {
        var repoInput by remember(githubRepo) { mutableStateOf(githubRepo) }
        AlertDialog(
            onDismissRequest = { if (updateProgress == null) vm.dismissUpdateDialog() },
            title = {
                Text(
                    if (updateInfo != null) "Update Tersedia: v${updateInfo!!.latestVersion}"
                    else "Pembaruan Ex-File (v${BuildConfig.VERSION_NAME})",
                    fontWeight = FontWeight.Bold
                )
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (isCheckingUpdate) {
                        Text("Memeriksa pembaruan di GitHub...")
                        LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                    } else if (updateInfo != null) {
                        Text(updateInfo!!.title, fontWeight = FontWeight.SemiBold)
                        Text(updateInfo!!.releaseNotes, style = MaterialTheme.typography.bodySmall)
                    } else {
                        Text("Anda menggunakan versi terbaru: v${BuildConfig.VERSION_NAME}")
                    }

                    updateProgress?.let { (downloaded, total) ->
                        val frac = if (total > 0) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else 0f
                        val pct = (frac * 100).toInt()
                        Text(
                            "Mengunduh update: $pct% (${downloaded / 1024} KB / ${if (total > 0) "${total / 1024} KB" else "?"})",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium
                        )
                        LinearProgressIndicator(progress = { frac }, modifier = Modifier.fillMaxWidth())
                    }

                    OutlinedTextField(
                        value = repoInput,
                        onValueChange = { repoInput = it },
                        label = { Text("GitHub Repo (owner/repo)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                if (updateInfo != null && updateProgress == null) {
                    Button(onClick = { vm.downloadAndInstallUpdate() }) {
                        Text("Update Sekarang")
                    }
                } else if (updateProgress == null) {
                    Button(onClick = {
                        vm.setGithubRepo(repoInput)
                        vm.checkForUpdates(silent = false)
                    }) {
                        Text("Cek Update")
                    }
                }
            },
            dismissButton = {
                if (updateProgress == null) {
                    TextButton(onClick = { vm.dismissUpdateDialog() }) { Text("Tutup") }
                }
            }
        )
    }
}
