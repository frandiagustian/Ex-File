package com.exfile.explorer.ui.screens

import android.os.Environment
import android.text.format.Formatter
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Cloud
import androidx.compose.material.icons.filled.CloudQueue
import androidx.compose.material.icons.filled.Computer
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Dns
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderShared
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Lan
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Sync
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.exfile.explorer.data.db.RemoteAccountEntity
import com.exfile.explorer.model.FileCategory
import com.exfile.explorer.model.ProviderCategory
import com.exfile.explorer.model.ProviderType
import com.exfile.explorer.ui.ExplorerViewModel
import com.exfile.explorer.ui.SubScreen
import com.exfile.explorer.ui.components.ProviderBrandIcon
import com.exfile.explorer.ui.components.tvFocusableClickable
import com.exfile.explorer.ui.theme.CxColors

@Composable
fun LocalTabScreen(vm: ExplorerViewModel) {
    val context = LocalContext.current
    val volumes by vm.volumes.collectAsState()
    val bookmarks by vm.bookmarks.collectAsState()
    val recycleItems by vm.recycleBinItems.collectAsState()

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    "Storage & Memory (${volumes.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                IconButton(onClick = { vm.refreshVolumes() }) {
                    Icon(Icons.Default.Refresh, contentDescription = "Refresh Memory")
                }
            }
        }
        items(volumes) { vol ->
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .tvFocusableClickable { vm.openLocalDirectory(vol.path, vol.label) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(CxColors.PrimaryBlue.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (vol.isRemovable) Icons.Default.SdStorage else Icons.Default.PhoneAndroid,
                            contentDescription = null,
                            tint = CxColors.PrimaryBlue
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(vol.label, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleSmall)
                        Spacer(Modifier.height(6.dp))
                        LinearProgressIndicator(
                            progress = { vol.usedFraction },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(7.dp)
                                .clip(RoundedCornerShape(4.dp)),
                            color = if (vol.usedFraction > 0.88f) CxColors.VideoRed else CxColors.PrimaryBlue
                        )
                        Spacer(Modifier.height(6.dp))
                        val usedStr = Formatter.formatShortFileSize(context, vol.usedBytes)
                        val totalStr = Formatter.formatShortFileSize(context, vol.totalBytes)
                        val freeStr = Formatter.formatShortFileSize(context, vol.freeBytes)
                        Text(
                            "$usedStr / $totalStr  ($freeStr free)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                        )
                    }
                }
            }
        }

        item {
            Spacer(Modifier.height(4.dp))
            Text("Tools & Quick Access", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
        }

        item {
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                QuickTile(
                    title = "Downloads",
                    icon = Icons.Default.Download,
                    tint = CxColors.DocBlue,
                    modifier = Modifier.weight(1f)
                ) {
                    val dl = Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS).absolutePath
                    vm.openLocalDirectory(dl, "Downloads")
                }
                QuickTile(
                    title = "Apps",
                    icon = Icons.Default.Android,
                    tint = CxColors.AppGreen,
                    modifier = Modifier.weight(1f)
                ) { vm.openAppManager() }
                QuickTile(
                    title = "Analyze",
                    icon = Icons.Default.Analytics,
                    tint = CxColors.AnalyzeCyan,
                    modifier = Modifier.weight(1f)
                ) { vm.runStorageAnalysis() }
                QuickTile(
                    title = "Recycle Bin (${recycleItems.size})",
                    icon = Icons.Default.Delete,
                    tint = CxColors.TrashSlate,
                    modifier = Modifier.weight(1f)
                ) { vm.openSubScreen(SubScreen.RECYCLE_BIN) }
            }
        }

        if (bookmarks.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                Text("Favorites", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            }
            items(bookmarks) { bm ->
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusableClickable { vm.loadDirectory(bm.providerId, bm.name, bm.path) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Bookmark, contentDescription = null, tint = CxColors.FolderAmber)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(bm.name, fontWeight = FontWeight.Medium)
                            Text(bm.path, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                        }
                        IconButton(onClick = { vm.removeBookmark(bm.path) }) {
                            Icon(Icons.Default.Delete, contentDescription = "Remove")
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun LibraryTabScreen(vm: ExplorerViewModel) {
    val categories = listOf(
        Triple("Images", Icons.Default.Image, CxColors.ImagePink) to { vm.openLibraryCategory(FileCategory.IMAGE, "Images") },
        Triple("Audio", Icons.Default.AudioFile, CxColors.AudioPurple) to { vm.openLibraryCategory(FileCategory.AUDIO, "Audio") },
        Triple("Video", Icons.Default.VideoFile, CxColors.VideoRed) to { vm.openLibraryCategory(FileCategory.VIDEO, "Video") },
        Triple("Documents", Icons.Default.Description, CxColors.DocBlue) to { vm.openLibraryCategory(FileCategory.DOCUMENT, "Documents") },
        Triple("Archives", Icons.Default.FolderZip, CxColors.ArchiveOrange) to { vm.openLibraryCategory(FileCategory.ARCHIVE, "Archives") },
        Triple("APKs", Icons.Default.Android, CxColors.AppGreen) to { vm.openLibraryCategory(FileCategory.APK, "APKs") },
        Triple("New Files", Icons.Default.NewReleases, CxColors.CloudTeal) to { vm.openRecentFiles() }
    )

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 150.dp),
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(categories) { (meta, action) ->
            val (title, icon, tint) = meta
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(120.dp)
                    .tvFocusableClickable { action() },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .background(tint.copy(alpha = 0.16f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(28.dp))
                    }
                    Spacer(Modifier.height(10.dp))
                    Text(title, fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}

@Composable
fun NetworkTabScreen(
    vm: ExplorerViewModel,
    onOpenAddRemote: () -> Unit
) {
    val accounts by vm.remoteAccounts.collectAsState()
    val syncPairs by vm.syncPairs.collectAsState()
    val syncProgress by vm.syncProgress.collectAsState()
    val pcRunning by vm.pcAccessRunning.collectAsState()
    val pcUrl by vm.pcAccessUrl.collectAsState()
    val pcPin by vm.pcAccessPin.collectAsState()

    val cloudAccounts = accounts.filter {
        runCatching { ProviderType.valueOf(it.type).category == ProviderCategory.CLOUD }.getOrDefault(false)
    }
    val remoteAccounts = accounts.filter {
        runCatching { ProviderType.valueOf(it.type).category != ProviderCategory.CLOUD }.getOrDefault(true)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // CX File Explorer style: "Network" top section (Access from network + New location)
        item {
            Text(
                "Network",
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }

        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .tvFocusableClickable { vm.togglePcAccess() },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(CxColors.PrimaryBlue.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Wifi, contentDescription = null, tint = CxColors.PrimaryBlue)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Access from network", fontWeight = FontWeight.SemiBold)
                        Text(
                            if (pcRunning && pcUrl != null) "Active: $pcUrl • PIN: ${pcPin ?: ""}"
                            else "Manage STB files from PC or phone browser (PIN protected)",
                            style = MaterialTheme.typography.bodySmall,
                            color = if (pcRunning) CxColors.AppGreen else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                        )
                    }
                    Button(
                        onClick = { vm.togglePcAccess() },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (pcRunning) CxColors.VideoRed else CxColors.PrimaryBlue
                        )
                    ) {
                        Text(if (pcRunning) "Stop" else "Start")
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .tvFocusableClickable { vm.openSubScreen(SubScreen.SYNC_MANAGER) },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(CxColors.CloudTeal.copy(alpha = 0.14f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Sync, contentDescription = null, tint = CxColors.CloudTeal)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Auto-Sync Center", fontWeight = FontWeight.SemiBold)
                        Text(
                            syncProgress?.let { "Syncing ${it.currentFile} (${it.processedFiles}/${it.totalFiles})" }
                                ?: "${syncPairs.size} active sync rule(s) • 2-Way / Mirror",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                        )
                    }
                    OutlinedButton(onClick = { vm.openSubScreen(SubScreen.SYNC_MANAGER) }) {
                        Text("Sync")
                    }
                }
            }
        }

        item {
            Card(
                modifier = Modifier
                    .fillMaxWidth()
                    .tvFocusableClickable { onOpenAddRemote() },
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(CircleShape)
                            .background(CxColors.AppGreen.copy(alpha = 0.15f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, tint = CxColors.AppGreen)
                    }
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("New location", fontWeight = FontWeight.SemiBold)
                        Text(
                            "Add Cloud (Google Drive, Dropbox, OneDrive, MEGA...) or Remote (SMB, Synology, FTP, WebDAV)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                        )
                    }
                }
            }
        }

        if (cloudAccounts.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    "Cloud",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
            items(cloudAccounts, key = { it.id }) { acc ->
                CxNetworkLocationRow(
                    account = acc,
                    onOpen = { vm.openRemoteAccount(acc) },
                    onOpenWeb = if (acc.host == "web") ({ vm.openCloudInWeb(acc) }) else null,
                    onDelete = { vm.deleteRemoteAccount(acc.id) }
                )
            }
        }

        if (remoteAccounts.isNotEmpty()) {
            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    "Remote",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
            items(remoteAccounts, key = { it.id }) { acc ->
                CxNetworkLocationRow(
                    account = acc,
                    onOpen = { vm.openRemoteAccount(acc) },
                    onDelete = { vm.deleteRemoteAccount(acc.id) }
                )
            }
        }

        if (accounts.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(Icons.Default.CloudQueue, contentDescription = null, modifier = Modifier.size(40.dp), tint = CxColors.CloudTeal)
                        Spacer(Modifier.height(10.dp))
                        Text(
                            "No Cloud or Remote locations added",
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Select 'New location' above to connect Google Drive, Dropbox, OneDrive, MEGA, TeraBox, Synology Drive/NAS, SMB, FTP, SFTP, or WebDAV.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CxNetworkLocationRow(
    account: RemoteAccountEntity,
    onOpen: () -> Unit,
    onOpenWeb: (() -> Unit)? = null,
    onDelete: () -> Unit
) {
    val pType = runCatching { ProviderType.valueOf(account.type) }.getOrNull()
    val (icon, tint) = providerVisual(pType)
    var menuExpanded by remember { mutableStateOf(false) }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusableClickable(onClick = onOpen),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(44.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(tint.copy(alpha = 0.14f)),
                contentAlignment = Alignment.Center
            ) {
                ProviderBrandIcon(type = pType, size = 28.dp)
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(account.name, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val subtitle = buildString {
                    append(pType?.displayName ?: account.type)
                    if (account.host.isNotBlank()) {
                        append(" • ")
                        append(account.host)
                        if (account.port > 0) append(":${account.port}")
                    } else if (account.username.isNotBlank()) {
                        append(" • ")
                        append(account.username)
                    }
                }
                Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Surface(
                shape = RoundedCornerShape(6.dp),
                color = tint.copy(alpha = 0.12f)
            ) {
                Text(
                    pType?.shortBadge ?: account.type,
                    style = MaterialTheme.typography.labelSmall,
                    color = tint,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "Options")
                }
                DropdownMenu(expanded = menuExpanded, onDismissRequest = { menuExpanded = false }) {
                    DropdownMenuItem(
                        text = { Text("Open") },
                        onClick = { menuExpanded = false; onOpen() }
                    )
                    if (onOpenWeb != null) {
                        DropdownMenuItem(
                            text = { Text("Open in Web") },
                            onClick = { menuExpanded = false; onOpenWeb() }
                        )
                    }
                    HorizontalDivider()
                    DropdownMenuItem(
                        text = { Text("Remove", color = CxColors.VideoRed) },
                        onClick = { menuExpanded = false; onDelete() }
                    )
                }
            }
        }
    }
}

fun providerVisual(type: ProviderType?): Pair<ImageVector, Color> = when (type) {
    ProviderType.GOOGLE_DRIVE -> Icons.Default.Cloud to Color(0xFF34A853)
    ProviderType.DROPBOX -> Icons.Default.Cloud to Color(0xFF0061FF)
    ProviderType.ONEDRIVE -> Icons.Default.Cloud to Color(0xFF0078D4)
    ProviderType.MEGA -> Icons.Default.Cloud to Color(0xFFD9272E)
    ProviderType.TERABOX -> Icons.Default.Cloud to Color(0xFF006EFF)
    ProviderType.ICLOUD -> Icons.Default.Cloud to Color(0xFF007AFF)
    ProviderType.SYNOLOGY_DRIVE -> Icons.Default.Sync to Color(0xFF0077C8)
    ProviderType.SYNOLOGY_DSM -> Icons.Default.Storage to CxColors.SynologyBlue
    ProviderType.OPENMEDIAVAULT -> Icons.Default.Storage to Color(0xFF5DACDF)
    ProviderType.NEXTCLOUD -> Icons.Default.CloudQueue to Color(0xFF0082C9)
    ProviderType.OWNCLOUD -> Icons.Default.CloudQueue to Color(0xFF1D2D44)
    ProviderType.WEBDAV -> Icons.Default.FolderShared to CxColors.CloudTeal
    ProviderType.SMB -> Icons.Default.Lan to CxColors.FolderAmber
    ProviderType.SSH -> Icons.Default.Computer to Color(0xFF4ADE80)
    ProviderType.SFTP -> Icons.Default.Computer to CxColors.AudioPurple
    ProviderType.FTP, ProviderType.FTPS -> Icons.Default.Computer to CxColors.ArchiveOrange
    null -> Icons.Default.Cloud to CxColors.CloudTeal
}

@Composable
private fun QuickTile(
    title: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Card(
        modifier = modifier
            .height(96.dp)
            .tvFocusableClickable(onClick = onClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(8.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(28.dp))
            Spacer(Modifier.height(6.dp))
            Text(title, style = MaterialTheme.typography.labelMedium, maxLines = 1)
        }
    }
}
