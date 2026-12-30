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
import androidx.compose.material.icons.filled.FileCopy
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.Restore
import androidx.compose.material.icons.filled.SaveAlt
import androidx.compose.material.icons.filled.SdStorage
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
            Text("Analisis & Pembersihan", fontWeight = FontWeight.Bold, style = MaterialTheme.typography.titleMedium)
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
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text("Menganalisis penyimpanan...")
            }
            return
        }

        val r = report!!
        val recycleBytes = recycleItems.sumOf { it.size }
        val categoryRows = listOf(
            Triple("Gambar", r.gambarBytes, CxColors.ImagePink),
            Triple("Video", r.videoBytes, CxColors.VideoRed),
            Triple("Arsip", r.arsipBytes, CxColors.ArchiveOrange),
            Triple("Audio", r.audioBytes, CxColors.AudioPurple),
            Triple("Dokumen", r.dokumenBytes, CxColors.DocBlue),
            Triple("Lainnya", r.lainnyaBytes, CxColors.TrashSlate)
        )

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
                    subtitle = "${r.cacheFiles.size} file • ${Formatter.formatShortFileSize(context, r.cacheBytes)}",
                    icon = Icons.Default.CleaningServices,
                    tint = CxColors.ArchiveOrange,
                    actionLabel = "Bersihkan",
                    actionEnabled = r.cacheFiles.isNotEmpty(),
                    onCardClick = {},
                    onActionClick = { vm.cleanCacheFiles() }
                )
            }
            item {
                CleanActionCard(
                    title = "Aplikasi yang tidak digunakan",
                    subtitle = "${r.installedApps.size} aplikasi • ${Formatter.formatShortFileSize(context, r.appsTotalBytes)}",
                    icon = Icons.Default.Android,
                    tint = CxColors.AppGreen,
                    actionLabel = "Kelola",
                    actionEnabled = true,
                    onCardClick = { vm.openAppManager(false) },
                    onActionClick = { vm.openAppManager(false) }
                )
            }
            item {
                CleanActionCard(
                    title = "File Duplikat",
                    subtitle = "${r.duplicateGroups.size} grup • Hemat ${Formatter.formatShortFileSize(context, r.duplicateWasteBytes)}",
                    icon = Icons.Default.FileCopy,
                    tint = CxColors.AnalyzeCyan,
                    actionLabel = "Hapus",
                    actionEnabled = r.duplicateGroups.isNotEmpty(),
                    onCardClick = {},
                    onActionClick = { vm.cleanDuplicateFiles() }
                )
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

                        // Stacked multi-color CX bar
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
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .tvFocusableClickable { vm.openAppManager(false) },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                ) {
                    Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Android, contentDescription = null, tint = CxColors.AppGreen)
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Aplikasi", fontWeight = FontWeight.SemiBold)
                            Text(
                                "${r.installedApps.size} aplikasi terpasang • ${Formatter.formatShortFileSize(context, r.appsTotalBytes)}",
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                        OutlinedButton(onClick = { vm.openAppManager(false) }) {
                            Text("Buka")
                        }
                    }
                }
            }

            item {
                Text(
                    "File Besar (${r.largeFiles.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
            }
            if (r.largeFiles.isEmpty()) {
                item {
                    Text(
                        "Tidak ada file >= 50 MB di penyimpanan ini.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f)
                    )
                }
            } else {
                items(r.largeFiles.take(20), key = { it.path }) { item ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Row(modifier = Modifier.padding(10.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.name, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Text(item.path, style = MaterialTheme.typography.bodySmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Text(item.formattedSize(), fontWeight = FontWeight.Bold, color = CxColors.ArchiveOrange)
                            IconButton(onClick = { vm.deleteAnalyzedFile(item.path) }) {
                                Icon(Icons.Default.DeleteForever, contentDescription = "Hapus", tint = CxColors.VideoRed)
                            }
                        }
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
    onCardClick: () -> Unit,
    onActionClick: () -> Unit
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .tvFocusableClickable(onClick = onCardClick),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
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
                Text(title, fontWeight = FontWeight.SemiBold)
                Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f))
            }
            Button(onClick = onActionClick, enabled = actionEnabled) {
                Text(actionLabel)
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
