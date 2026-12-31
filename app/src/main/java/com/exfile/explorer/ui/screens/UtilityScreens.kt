package com.exfile.explorer.ui.screens

import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.CleaningServices
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.exfile.explorer.ui.ExplorerViewModel
import com.exfile.explorer.ui.SubScreen
import com.exfile.explorer.ui.components.tvFocusableClickable
import com.exfile.explorer.ui.theme.CxColors

@Composable
fun StorageAnalyzerScreen(vm: ExplorerViewModel) {
    val report by vm.analysisReport.collectAsState()
    val isLoading by vm.isLoading.collectAsState()
    val analysisProgress by vm.analysisProgress.collectAsState()
    val volumes by vm.volumes.collectAsState()
    val recycleItems by vm.recycleBinItems.collectAsState()
    val context = LocalContext.current

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { vm.navigateBack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
            }
            Text("Analisis & Pembersihan", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            IconButton(onClick = { vm.runStorageAnalysis(report?.rootPath, forceRefresh = true) }) {
                Icon(Icons.Default.Refresh, "Analisis Ulang")
            }
        }

        // Memory / Storage selector (Main Storage + Inserted SD Card / USB Drives)
        if (volumes.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(volumes, key = { it.id }) { vol ->
                    val isSelected = report?.rootPath == vol.path
                    Card(
                        modifier = Modifier
                            .width(220.dp)
                            .tvFocusableClickable { vm.runStorageAnalysis(vol.path) },
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            else MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                if (vol.isRemovable) Icons.Default.SdStorage else Icons.Default.PhoneAndroid,
                                contentDescription = null,
                                tint = if (vol.isRemovable) CxColors.ArchiveOrange else CxColors.PrimaryBlue
                            )
                            Spacer(Modifier.width(10.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(vol.label, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Spacer(Modifier.height(4.dp))
                                LinearProgressIndicator(
                                    progress = { vol.usedFraction },
                                    modifier = Modifier.fillMaxWidth().height(5.dp).clip(RoundedCornerShape(3.dp))
                                )
                                Spacer(Modifier.height(3.dp))
                                Text(
                                    "${Formatter.formatShortFileSize(context, vol.usedBytes)} / ${Formatter.formatShortFileSize(context, vol.totalBytes)}",
                                    style = MaterialTheme.typography.labelSmall
                                )
                            }
                        }
                    }
                }
            }
        }

        if (isLoading || report == null) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
            Column(
                modifier = Modifier.fillMaxSize().padding(24.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Menganalisis penyimpanan...", fontWeight = FontWeight.SemiBold)
                Spacer(Modifier.height(8.dp))
                analysisProgress?.let { (count, name) ->
                    Text(
                        "$count file dipindai • $name",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            return
        }

        val r = report!!
        val recycleBytes = recycleItems.sumOf { it.size }
        val largeBytes = r.largeFiles.sumOf { it.size }
        val categoryRows = listOf(
            Triple("Gambar", r.gambarBytes, CxColors.ImagePink),
            Triple("Video", r.videoBytes, CxColors.VideoRed),
            Triple("Arsip", r.arsipBytes, CxColors.ArchiveOrange),
            Triple("Audio", r.audioBytes, CxColors.AudioPurple),
            Triple("Dokumen", r.dokumenBytes, CxColors.DocBlue),
            Triple("Lainnya", r.lainnyaBytes, CxColors.TrashSlate)
        )

        var expandCache by remember { mutableStateOf(false) }
        var expandUnusedApps by remember { mutableStateOf(false) }
        var expandDuplicates by remember { mutableStateOf(false) }
        var expandLargeFiles by remember { mutableStateOf(false) }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Section: Hapus (Clean)
            item {
                Text(
                    "Hapus",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
            item {
                CleanActionCard(
                    title = "Keranjang Sampah",
                    subtitle = "${recycleItems.size} item • ${Formatter.formatShortFileSize(context, recycleBytes)}",
                    icon = Icons.Default.Delete,
                    tint = CxColors.TrashSlate,
                    actionLabel = "Kosongkan",
                    actionEnabled = recycleItems.isNotEmpty(),
                    onCardClick = { vm.openSubScreen(SubScreen.RECYCLE_BIN) },
                    onActionClick = { vm.emptyRecycleBin() }
                )
            }
            item {
                CleanActionCard(
                    title = "File Cache",
                    subtitle = "${r.cacheFiles.size} file • ${Formatter.formatShortFileSize(context, r.cacheBytes)} (ketuk untuk lihat)",
                    icon = Icons.Default.CleaningServices,
                    tint = CxColors.ArchiveOrange,
                    actionLabel = "Bersihkan",
                    actionEnabled = r.cacheFiles.isNotEmpty(),
                    expanded = expandCache,
                    onCardClick = { expandCache = !expandCache },
                    onActionClick = { vm.cleanCacheFiles() }
                ) {
                    if (r.cacheFiles.isEmpty()) {
                        Text("Tidak ada file cache.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        r.cacheFiles.take(50).forEach { cf ->
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(cf.name, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(cf.path, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                                }
                                Text(cf.formattedSize(), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.SemiBold)
                                IconButton(onClick = { vm.deleteAnalyzedFile(cf.path) }) {
                                    Icon(Icons.Default.DeleteForever, "Hapus", tint = CxColors.VideoRed, modifier = Modifier.size(18.dp))
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
            item {
                CleanActionCard(
                    title = "Aplikasi yang tidak digunakan",
                    subtitle = "${r.installedApps.size} aplikasi • diurutkan paling lama tidak dipakai",
                    icon = Icons.Default.Android,
                    tint = CxColors.AppGreen,
                    actionLabel = "Kelola",
                    actionEnabled = true,
                    expanded = expandUnusedApps,
                    onCardClick = { expandUnusedApps = !expandUnusedApps },
                    onActionClick = { vm.openAppManager(false) }
                ) {
                    val sortedOldest = r.installedApps.sortedBy { it.lastUsedTime }
                    if (sortedOldest.isEmpty()) {
                        Text("Tidak ada aplikasi pengguna.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        sortedOldest.take(30).forEach { appInfo ->
                            val daysAgo = if (appInfo.lastUsedTime > 0L) {
                                ((System.currentTimeMillis() - appInfo.lastUsedTime) / (1000L * 60 * 60 * 24)).coerceAtLeast(0L)
                            } else -1L
                            val lastUsedLabel = when {
                                daysAgo < 0L -> "Belum diketahui"
                                daysAgo == 0L -> "Hari ini"
                                else -> "$daysAgo hari lalu"
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(appInfo.appName, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        "Terakhir dipakai: $lastUsedLabel • ${Formatter.formatShortFileSize(context, appInfo.sizeBytes)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                                    )
                                }
                                TextButton(onClick = {
                                    val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:${appInfo.packageName}"))
                                    context.startActivity(intent)
                                }) { Text("Uninstall") }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }
            item {
                CleanActionCard(
                    title = "File Duplikat",
                    subtitle = "${r.duplicateGroups.size} grup • Hemat ${Formatter.formatShortFileSize(context, r.duplicateWasteBytes)} (ketuk untuk lihat)",
                    icon = Icons.Default.FileCopy,
                    tint = CxColors.AnalyzeCyan,
                    actionLabel = "Hapus",
                    actionEnabled = r.duplicateGroups.isNotEmpty(),
                    expanded = expandDuplicates,
                    onCardClick = { expandDuplicates = !expandDuplicates },
                    onActionClick = { vm.cleanDuplicateFiles() }
                ) {
                    if (r.duplicateGroups.isEmpty()) {
                        Text("Tidak ditemukan file duplikat.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        r.duplicateGroups.take(20).forEachIndexed { idx, group ->
                            Text("Grup #${idx + 1} (${group.first().formattedSize()})", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                            group.forEachIndexed { itemIdx, dupItem ->
                                val isOriginal = itemIdx == 0
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(4.dp),
                                        color = if (isOriginal) CxColors.AppGreen.copy(alpha = 0.16f) else CxColors.VideoRed.copy(alpha = 0.16f)
                                    ) {
                                        Text(
                                            if (isOriginal) "Original" else "Duplikat",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isOriginal) CxColors.AppGreen else CxColors.VideoRed,
                                            fontWeight = FontWeight.Bold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                    Spacer(Modifier.width(8.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(dupItem.name, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            dupItem.path.substringBeforeLast('/', dupItem.path),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    if (!isOriginal) {
                                        IconButton(onClick = { vm.deleteAnalyzedFile(dupItem.path) }) {
                                            Icon(Icons.Default.DeleteForever, "Hapus Duplikat", tint = CxColors.VideoRed, modifier = Modifier.size(18.dp))
                                        }
                                    }
                                }
                            }
                            HorizontalDivider()
                        }
                    }
                }
            }

            // Section: Analisis (Analyze)
            item {
                Spacer(Modifier.height(4.dp))
                Text(
                    "Analisis",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold
                )
            }
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Penyimpanan Utama", fontWeight = FontWeight.Bold)
                            Text(
                                Formatter.formatShortFileSize(context, r.totalScannedBytes),
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }

                        if (r.totalScannedBytes > 0) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(12.dp)
                                    .clip(RoundedCornerShape(6.dp))
                            ) {
                                categoryRows.forEach { (_, bytes, color) ->
                                    val weight = (bytes.toFloat() / r.totalScannedBytes.toFloat()).coerceAtLeast(0f)
                                    if (weight > 0.005f) {
                                        Box(
                                            modifier = Modifier
                                                .weight(weight)
                                                .height(12.dp)
                                                .background(color)
                                        )
                                    }
                                }
                            }
                        }

                        categoryRows.forEach { (label, bytes, color) ->
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(10.dp)
                                        .clip(CircleShape)
                                        .background(color)
                                )
                                Spacer(Modifier.width(10.dp))
                                Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                                Text(
                                    Formatter.formatShortFileSize(context, bytes),
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium
                                )
                            }
                        }
                    }
                }
            }

            item {
                CleanActionCard(
                    title = "Aplikasi",
                    subtitle = "${r.installedApps.size} aplikasi terpasang • ${Formatter.formatShortFileSize(context, r.appsTotalBytes)}",
                    icon = Icons.Default.Android,
                    tint = CxColors.AppGreen,
                    actionLabel = "Buka",
                    actionEnabled = true,
                    onCardClick = { vm.openAppManager(false) },
                    onActionClick = { vm.openAppManager(false) }
                )
            }

            item {
                CleanActionCard(
                    title = "File Besar",
                    subtitle = "${r.largeFiles.size} file (>= 50 MB) • ${Formatter.formatShortFileSize(context, largeBytes)} (ketuk untuk lihat)",
                    icon = Icons.Default.FolderOpen,
                    tint = CxColors.VideoRed,
                    actionLabel = if (expandLargeFiles) "Tutup" else "Lihat",
                    actionEnabled = r.largeFiles.isNotEmpty(),
                    expanded = expandLargeFiles,
                    onCardClick = { expandLargeFiles = !expandLargeFiles },
                    onActionClick = { expandLargeFiles = !expandLargeFiles }
                ) {
                    r.largeFiles.take(30).forEach { lf ->
                        Row(
                            modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(lf.name, fontWeight = FontWeight.Medium, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(lf.path, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f), maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text(lf.formattedSize(), fontWeight = FontWeight.Bold, color = CxColors.ArchiveOrange, style = MaterialTheme.typography.labelSmall)
                            IconButton(onClick = { vm.deleteAnalyzedFile(lf.path) }) {
                                Icon(Icons.Default.DeleteForever, "Hapus", tint = CxColors.VideoRed, modifier = Modifier.size(18.dp))
                            }
                        }
                        HorizontalDivider()
                    }
                }
            }
        }
    }
}

@Composable
private fun CleanActionCard(
    title: String,
    subtitle: String,
    icon: ImageVector,
    tint: Color,
    actionLabel: String,
    actionEnabled: Boolean,
    expanded: Boolean = false,
    onCardClick: () -> Unit,
    onActionClick: () -> Unit,
    expandedContent: (@Composable () -> Unit)? = null
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusableClickable(onClick = onCardClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(tint.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(icon, contentDescription = null, tint = tint)
                }
                Spacer(Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(title, fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f, fill = false))
                        if (expandedContent != null) {
                            Spacer(Modifier.width(4.dp))
                            Icon(
                                if (expanded) Icons.Default.ExpandLess else Icons.Default.ExpandMore,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                    Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
                }
                Button(onClick = onActionClick, enabled = actionEnabled) {
                    Text(actionLabel)
                }
            }
            if (expanded && expandedContent != null) {
                Spacer(Modifier.height(10.dp))
                HorizontalDivider()
                Spacer(Modifier.height(6.dp))
                expandedContent()
            }
        }
    }
}

@Composable
fun RecycleBinScreen(vm: ExplorerViewModel) {
    val items by vm.recycleBinItems.collectAsState()
    val context = LocalContext.current

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { vm.navigateBack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
            }
            Text("Recycle Bin (${items.size})", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            if (items.isNotEmpty()) {
                Button(onClick = { vm.emptyRecycleBin() }) {
                    Icon(Icons.Default.DeleteForever, null)
                    Spacer(Modifier.width(4.dp))
                    Text("Empty")
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(items, key = { it.id }) { item ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(item.name, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${Formatter.formatShortFileSize(context, item.size)} • ${item.originalPath}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        IconButton(onClick = { vm.restoreRecycleItem(item) }) {
                            Icon(Icons.Default.Restore, "Restore", tint = CxColors.AppGreen)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AppManagerScreen(vm: ExplorerViewModel) {
    val apps by vm.installedApps.collectAsState()
    val isLoading by vm.isLoading.collectAsState()
    var showSystem by remember { mutableStateOf(false) }
    val context = LocalContext.current

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth().padding(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { vm.navigateBack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
            }
            Text("App Manager (${apps.size})", fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
            Text("System", style = MaterialTheme.typography.bodySmall)
            Spacer(Modifier.width(6.dp))
            Switch(checked = showSystem, onCheckedChange = {
                showSystem = it
                vm.openAppManager(it)
            })
        }

        if (isLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            items(apps, key = { it.packageName }) { appInfo ->
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(modifier = Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Android, null, tint = CxColors.AppGreen)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(appInfo.appName, fontWeight = FontWeight.SemiBold)
                            Text(
                                "${appInfo.packageName} • v${appInfo.versionName} • ${Formatter.formatShortFileSize(context, appInfo.sizeBytes)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        IconButton(onClick = { vm.backupAppApk(appInfo) }) {
                            Icon(Icons.Default.SaveAlt, "Backup APK", tint = CxColors.PrimaryBlue)
                        }
                        if (!appInfo.isSystemApp) {
                            TextButton(onClick = {
                                val intent = Intent(Intent.ACTION_DELETE, Uri.parse("package:${appInfo.packageName}"))
                                context.startActivity(intent)
                            }) { Text("Uninstall") }
                        }
                    }
                }
            }
        }
    }
}
