package com.exfile.explorer.ui.screens

import android.os.Environment
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.OpenInBrowser
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.exfile.explorer.data.provider.DiscoveredLanDevice
import com.exfile.explorer.data.provider.LanScanner
import com.exfile.explorer.data.provider.OAuthHelper
import com.exfile.explorer.model.ConflictPolicy
import com.exfile.explorer.model.ProviderCategory
import com.exfile.explorer.model.ProviderType
import com.exfile.explorer.model.SyncDirection
import com.exfile.explorer.ui.ExplorerViewModel
import com.exfile.explorer.ui.components.ProviderBrandIcon
import com.exfile.explorer.ui.components.tvFocusableClickable
import com.exfile.explorer.ui.theme.CxColors
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun AddRemoteAccountDialog(
    vm: ExplorerViewModel,
    onDismiss: () -> Unit,
    onSave: (String, ProviderType, String, Int, String, String, String, Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var selectedType by remember { mutableStateOf<ProviderType?>(null) }
    var pickerTab by remember { mutableIntStateOf(0) } // 0 = Cloud, 1 = Remote / LAN

    if (selectedType == null) {
        val cloudProviders = ProviderType.entries.filter { it.category == ProviderCategory.CLOUD }
        val remoteProviders = ProviderType.entries.filter { it.category != ProviderCategory.CLOUD }
        val activeList = if (pickerTab == 0) cloudProviders else remoteProviders

        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text("New location", fontWeight = FontWeight.Bold) },
            text = {
                Column(modifier = Modifier.fillMaxWidth()) {
                    TabRow(selectedTabIndex = pickerTab) {
                        Tab(
                            selected = pickerTab == 0,
                            onClick = { pickerTab = 0 },
                            text = { Text("Cloud (${cloudProviders.size})") }
                        )
                        Tab(
                            selected = pickerTab == 1,
                            onClick = { pickerTab = 1 },
                            text = { Text("Remote (${remoteProviders.size})") }
                        )
                    }
                    Spacer(Modifier.height(12.dp))
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        activeList.chunked(2).forEach { pair ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                pair.forEach { pType ->
                                    Card(
                                        modifier = Modifier
                                            .weight(1f)
                                            .tvFocusableClickable {
                                                selectedType = pType
                                            },
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                    ) {
                                        Column(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(vertical = 14.dp, horizontal = 8.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally
                                        ) {
                                            ProviderBrandIcon(
                                                type = pType,
                                                size = 34.dp,
                                                modifier = Modifier.padding(bottom = 8.dp)
                                            )
                                            Text(
                                                pType.shortBadge,
                                                fontWeight = FontWeight.SemiBold,
                                                style = MaterialTheme.typography.bodySmall
                                            )
                                        }
                                    }
                                }
                                if (pair.size == 1) {
                                    Spacer(Modifier.weight(1f))
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {},
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
        )
    } else {
        val type = selectedType!!
        var name by remember(type) { mutableStateOf(type.displayName) }
        var host by remember(type) {
            mutableStateOf(
                when (type) {
                    ProviderType.TERABOX -> "www.terabox.com"
                    ProviderType.ICLOUD -> "www.icloud.com"
                    ProviderType.MEGA -> "g.api.mega.co.nz"
                    else -> ""
                }
            )
        }
        var port by remember(type) { mutableStateOf(type.defaultPort.toString()) }
        var username by remember(type) { mutableStateOf("") }
        var passwordOrToken by remember(type) { mutableStateOf("") }
        var passwordVisible by remember(type) { mutableStateOf(false) }
        var sharePath by remember(type) {
            mutableStateOf(if (type == ProviderType.SMB || type == ProviderType.OPENMEDIAVAULT) "Public" else "/")
        }
        var useHttps by remember(type) { mutableStateOf(true) }
        var clientId by remember(type) { mutableStateOf("") }
        var showOAuthBrowser by remember(type) { mutableStateOf(false) }
        var testing by remember(type) { mutableStateOf(false) }
        var testStatus by remember(type) { mutableStateOf<Pair<Boolean, String>?>(null) }
        var scanningLan by remember(type) { mutableStateOf(false) }
        var lanDevices by remember(type) { mutableStateOf<List<DiscoveredLanDevice>>(emptyList()) }
        var lanScannedOnce by remember(type) { mutableStateOf(false) }

        val isOAuthCloud = type in setOf(ProviderType.GOOGLE_DRIVE, ProviderType.DROPBOX, ProviderType.ONEDRIVE)
        val supportsLanScan = type.category == ProviderCategory.LAN || type in setOf(ProviderType.SYNOLOGY_DSM, ProviderType.SYNOLOGY_DRIVE, ProviderType.WEBDAV)

        AlertDialog(
            onDismissRequest = onDismiss,
            title = {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = { selectedType = null }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                    ProviderBrandIcon(type = type, size = 28.dp)
                    Spacer(Modifier.width(10.dp))
                    Text(type.displayName, fontWeight = FontWeight.Bold)
                }
            },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (isOAuthCloud) {
                        if (type == ProviderType.GOOGLE_DRIVE || type == ProviderType.DROPBOX) {
                            val isDrive = type == ProviderType.GOOGLE_DRIVE
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                ProviderBrandIcon(type = type, size = 52.dp)
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    "Hubungkan ${type.displayName}",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    "Login dengan akun ${type.displayName} Anda untuk membuka folder & file langsung seperti CX File Explorer.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it },
                                label = { Text("Display Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    if (isDrive) vm.startGoogleDriveSignIn(name.ifBlank { "Google Drive" })
                                    else vm.startDropboxSignIn(name.ifBlank { "Dropbox" })
                                    onDismiss()
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.OpenInBrowser, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text(if (isDrive) "Sign in with Google" else "Sign in with Dropbox")
                            }
                            TextButton(
                                onClick = { showOAuthBrowser = !showOAuthBrowser },
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Text(if (showOAuthBrowser) "Sembunyikan Token Manual" else "Atau tempel Access Token manual")
                            }
                            if (showOAuthBrowser) {
                                OutlinedTextField(
                                    value = passwordOrToken,
                                    onValueChange = { passwordOrToken = it },
                                    label = { Text("OAuth2 Access Token") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        } else {
                            // OneDrive: clean Email + Password Web Sign-In (since Microsoft blocks direct password API) or Token
                            Column(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                ProviderBrandIcon(type = type, size = 48.dp)
                                Spacer(Modifier.height(6.dp))
                                Text("Hubungkan OneDrive", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(
                                    "Login dengan email & password akun Microsoft Anda.",
                                    style = MaterialTheme.typography.bodySmall
                                )
                            }
                            OutlinedTextField(
                                value = name,
                                onValueChange = { name = it },
                                label = { Text("Display Name") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Button(
                                onClick = {
                                    onDismiss()
                                    vm.openCloudWebLogin(ProviderType.ONEDRIVE)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Icon(Icons.Default.OpenInBrowser, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Login OneDrive (Email & Password)")
                            }
                            TextButton(
                                onClick = { showOAuthBrowser = !showOAuthBrowser },
                                modifier = Modifier.align(Alignment.End)
                            ) {
                                Text(if (showOAuthBrowser) "Sembunyikan Token Manual" else "Atau tempel OAuth2 Token manual")
                            }
                            if (showOAuthBrowser) {
                                OutlinedTextField(
                                    value = passwordOrToken,
                                    onValueChange = { passwordOrToken = it },
                                    label = { Text("OAuth2 Access Token") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                        }
                    } else {
                        val isSimplifiedCloud = type in setOf(ProviderType.MEGA, ProviderType.TERABOX, ProviderType.ICLOUD)
                        var showAdvancedServer by remember(type) { mutableStateOf(!isSimplifiedCloud) }
                        if (supportsLanScan) {
                            OutlinedButton(
                                onClick = {
                                    scanningLan = true
                                    lanScannedOnce = true
                                    scope.launch {
                                        lanDevices = LanScanner.scanLan(type)
                                        scanningLan = false
                                    }
                                },
                                enabled = !scanningLan,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                if (scanningLan) {
                                    CircularProgressIndicator(modifier = Modifier.height(18.dp).width(18.dp), strokeWidth = 2.dp)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Text(if (scanningLan) "Scanning local network..." else "Scan Local Network")
                            }
                            if (lanDevices.isNotEmpty()) {
                                Text("Found on LAN (tap to fill):", style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                                lanDevices.forEach { dev ->
                                    Card(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .tvFocusableClickable {
                                                host = dev.ip
                                                port = dev.port.toString()
                                                if (name == type.displayName) {
                                                    name = if (dev.hostname != dev.ip) dev.hostname else "${type.shortBadge} (${dev.ip})"
                                                }
                                            },
                                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            ProviderBrandIcon(type = dev.providerType, size = 22.dp)
                                            Spacer(Modifier.width(8.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(dev.hostname, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodySmall)
                                                Text("${dev.ip}:${dev.port}", style = MaterialTheme.typography.labelSmall)
                                            }
                                        }
                                    }
                                }
                            } else if (lanScannedOnce && !scanningLan) {
                                Text(
                                    "No ${type.shortBadge} devices found on ${LanScanner.getLocalSubnetPrefix() ?: "LAN"}.*",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                                )
                            }
                        }
                        OutlinedTextField(
                            value = name,
                            onValueChange = { name = it },
                            label = { Text("Display Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (showAdvancedServer) {
                            OutlinedTextField(
                                value = host,
                                onValueChange = { host = it },
                                label = {
                                    Text(
                                        if (type in setOf(ProviderType.SYNOLOGY_DRIVE, ProviderType.SYNOLOGY_DSM))
                                            "IP LAN/ZeroTier atau QuickConnect ID"
                                        else "Host / IP (e.g. 192.168.1.100)"
                                    )
                                },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            OutlinedTextField(
                                value = port,
                                onValueChange = { port = it },
                                label = { Text("Port") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        if (type != ProviderType.TERABOX) {
                            OutlinedTextField(
                                value = username,
                                onValueChange = { username = it },
                                label = { Text(if (isSimplifiedCloud) "Email / Akun" else "Username (optional for guest)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        OutlinedTextField(
                            value = passwordOrToken,
                            onValueChange = { passwordOrToken = it },
                            label = {
                                Text(
                                    when (type) {
                                        ProviderType.TERABOX -> "Cookie ndus TeraBox (atau gunakan Login Web)"
                                        ProviderType.ICLOUD -> "App-Specific Password / WebDAV Pass"
                                        else -> "Password / App Password"
                                    }
                                )
                            },
                            singleLine = true,
                            visualTransformation = if (passwordVisible) VisualTransformation.None else PasswordVisualTransformation(),
                            trailingIcon = {
                                IconButton(onClick = { passwordVisible = !passwordVisible }) {
                                    Icon(
                                        if (passwordVisible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                        contentDescription = "Toggle password"
                                    )
                                }
                            },
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (type in setOf(ProviderType.TERABOX, ProviderType.ICLOUD)) {
                            OutlinedButton(
                                onClick = {
                                    onDismiss()
                                    vm.openCloudWebLogin(type)
                                },
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text("Login ${type.shortBadge} via Web")
                            }
                        }
                        OutlinedTextField(
                            value = sharePath,
                            onValueChange = { sharePath = it },
                            label = {
                                Text(if (type == ProviderType.SMB) "Share Name (e.g. Public)" else "Base Path (e.g. /)")
                            },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                        if (type.category == ProviderCategory.NAS || type in setOf(ProviderType.TERABOX, ProviderType.ICLOUD, ProviderType.MEGA, ProviderType.SYNOLOGY_DRIVE)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text("Use HTTPS", modifier = Modifier.weight(1f))
                                Switch(checked = useHttps, onCheckedChange = { useHttps = it })
                            }
                        }
                        OutlinedButton(
                            onClick = {
                                testing = true
                                testStatus = null
                                scope.launch {
                                    val res = vm.testRemoteConnection(
                                        type = type,
                                        host = host,
                                        port = port.toIntOrNull() ?: type.defaultPort,
                                        username = username,
                                        passwordOrToken = passwordOrToken,
                                        shareOrBasePath = sharePath,
                                        useHttps = useHttps
                                    )
                                    testing = false
                                    testStatus = res.fold(
                                        onSuccess = { true to it },
                                        onFailure = { false to (it.message ?: "Connection failed") }
                                    )
                                }
                            },
                            enabled = !testing && host.isNotBlank(),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (testing) {
                                CircularProgressIndicator(modifier = Modifier.height(18.dp).width(18.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(8.dp))
                            }
                            Text(if (testing) "Testing..." else "Test Connection")
                        }
                    }

                    testStatus?.let { (ok, msg) ->
                        Text(
                            text = if (ok) "✓ $msg" else "✕ $msg",
                            color = if (ok) CxColors.AppGreen else CxColors.VideoRed,
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                }
            },
            confirmButton = {
                if ((type != ProviderType.GOOGLE_DRIVE && type != ProviderType.DROPBOX && type != ProviderType.ONEDRIVE) || showOAuthBrowser) {
                    Button(onClick = {
                        onSave(
                            name,
                            type,
                            host,
                            port.toIntOrNull() ?: type.defaultPort,
                            username,
                            passwordOrToken,
                            sharePath,
                            useHttps
                        )
                        onDismiss()
                    }) { Text("OK") }
                }
            },
            dismissButton = { TextButton(onClick = onDismiss) { Text("Cancel") } }
        )
    }
}

@Composable
fun SyncManagerScreen(vm: ExplorerViewModel) {
    val pairs by vm.syncPairs.collectAsState()
    val logs by vm.syncLogs.collectAsState()
    val accounts by vm.remoteAccounts.collectAsState()
    var subTab by remember { mutableIntStateOf(0) }
    var showAddSync by remember { mutableStateOf(false) }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { vm.navigateBack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text("Auto-Sync Center", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            Button(onClick = { showAddSync = true }, enabled = accounts.isNotEmpty()) {
                Icon(Icons.Default.Add, null)
                Spacer(Modifier.width(4.dp))
                Text("New Sync")
            }
        }

        TabRow(selectedTabIndex = subTab) {
            Tab(selected = subTab == 0, onClick = { subTab = 0 }, text = { Text("Sync Rules (${pairs.size})") })
            Tab(selected = subTab == 1, onClick = { subTab = 1 }, text = { Text("Sync Logs (${logs.size})") })
        }

        if (subTab == 0) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(pairs) { pair ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(pair.name, fontWeight = FontWeight.Bold)
                                    Text("${pair.localPath}  ⇄  ${pair.remotePath}", style = MaterialTheme.typography.bodySmall)
                                    Text(
                                        "${pair.direction} • Every ${pair.intervalMinutes}m • ${pair.lastSyncSummary}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = CxColors.CloudTeal
                                    )
                                }
                                Switch(checked = pair.enabled, onCheckedChange = { vm.toggleSyncPairEnabled(pair) })
                                IconButton(onClick = { vm.triggerSyncNow(pair.id) }) {
                                    Icon(Icons.Default.PlayArrow, "Sync Now", tint = CxColors.AppGreen)
                                }
                                IconButton(onClick = { vm.deleteSyncPair(pair.id) }) {
                                    Icon(Icons.Default.Delete, "Delete", tint = CxColors.VideoRed)
                                }
                            }
                        }
                    }
                }
            }
        } else {
            val fmt = remember { SimpleDateFormat("MM-dd HH:mm:ss", Locale.getDefault()) }
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(logs) { log ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                "[${log.action}] ${log.filePath}",
                                fontWeight = FontWeight.SemiBold,
                                color = if (log.isError) CxColors.VideoRed else MaterialTheme.colorScheme.onSurface
                            )
                            Text("${fmt.format(Date(log.timestamp))} • ${log.details}", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }
    }

    if (showAddSync && accounts.isNotEmpty()) {
        var name by remember { mutableStateOf("STB Backup") }
        var localPath by remember {
            mutableStateOf(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).absolutePath)
        }
        var selectedAcc by remember { mutableStateOf(accounts.first()) }
        var remotePath by remember { mutableStateOf("/STB_Sync") }
        var direction by remember { mutableStateOf(SyncDirection.TWO_WAY) }
        var conflict by remember { mutableStateOf(ConflictPolicy.KEEP_NEWER) }
        var interval by remember { mutableStateOf("30") }
        var wifiOnly by remember { mutableStateOf(true) }
        var excludes by remember { mutableStateOf("*.tmp,*.part,.DS_Store,Thumbs.db") }

        AlertDialog(
            onDismissRequest = { showAddSync = false },
            title = { Text("Create Auto-Sync Rule") },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState()), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Rule Name") })
                    OutlinedTextField(value = localPath, onValueChange = { localPath = it }, label = { Text("Local Folder Path") })
                    Text("Remote: ${selectedAcc.name} (${selectedAcc.type})", fontWeight = FontWeight.SemiBold)
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        accounts.take(3).forEach { acc ->
                            TextButton(onClick = { selectedAcc = acc }) { Text(acc.name) }
                        }
                    }
                    OutlinedTextField(value = remotePath, onValueChange = { remotePath = it }, label = { Text("Remote Folder Path") })
                    Text("Mode: ${direction.label}", fontWeight = FontWeight.Medium)
                    Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        SyncDirection.entries.forEach { d ->
                            TextButton(onClick = { direction = d }) { Text(d.name.take(6)) }
                        }
                    }
                    OutlinedTextField(value = interval, onValueChange = { interval = it }, label = { Text("Interval (minutes, min 15)") })
                    OutlinedTextField(value = excludes, onValueChange = { excludes = it }, label = { Text("Exclude Patterns") })
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Wi-Fi / Unmetered Only", modifier = Modifier.weight(1f))
                        Switch(checked = wifiOnly, onCheckedChange = { wifiOnly = it })
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    vm.saveSyncPair(
                        name = name,
                        localPath = localPath,
                        remoteAccountId = selectedAcc.id,
                        remotePath = remotePath,
                        direction = direction,
                        conflictPolicy = conflict,
                        intervalMinutes = interval.toIntOrNull() ?: 30,
                        wifiOnly = wifiOnly,
                        excludePatterns = excludes
                    )
                    showAddSync = false
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showAddSync = false }) { Text("Cancel") } }
        )
    }
}
