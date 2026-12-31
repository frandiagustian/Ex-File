package com.exfile.explorer.ui.screens

import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.BookmarkAdd
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.GridView
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SelectAll
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material.icons.filled.ViewList
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.exfile.explorer.model.FileCategory
import com.exfile.explorer.model.FileItem
import com.exfile.explorer.model.SortField
import com.exfile.explorer.model.SortOrder
import com.exfile.explorer.model.ViewMode
import com.exfile.explorer.ui.ExplorerViewModel
import com.exfile.explorer.ui.components.tvFocusableClickable
import com.exfile.explorer.ui.theme.CxColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun FileBrowserScreen(vm: ExplorerViewModel) {
    val files by vm.files.collectAsState()
    val currentPath by vm.currentPath.collectAsState()
    val providerName by vm.activeProviderName.collectAsState()
    val providerSubtitle by vm.activeProviderSubtitle.collectAsState()
    val storageQuota by vm.storageQuotaText.collectAsState()
    val isLoading by vm.isLoading.collectAsState()
    val selected by vm.selectedPaths.collectAsState()
    val clipboard by vm.clipboard.collectAsState()
    val viewMode by vm.viewMode.collectAsState()
    val showHidden by vm.showHidden.collectAsState()
    val searchQuery by vm.searchQuery.collectAsState()
    val lockedFolders by vm.lockedFolders.collectAsState()
    val lockedPaths = remember(lockedFolders) { lockedFolders.map { it.path }.toSet() }

    var showSearch by remember { mutableStateOf(false) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showOverflowMenu by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showZipDialog by remember { mutableStateOf(false) }
    var propertiesItem by remember { mutableStateOf<FileItem?>(null) }
    var renameTarget by remember { mutableStateOf<FileItem?>(null) }
    var unlockTarget by remember { mutableStateOf<FileItem?>(null) }
    var lockTarget by remember { mutableStateOf<FileItem?>(null) }

    Column(modifier = Modifier.fillMaxSize()) {
        // CX File Explorer Style Top Header
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 6.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = { vm.navigateBack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(providerName, fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.titleMedium, maxLines = 1)
                Text(
                    providerSubtitle.ifBlank { currentPath },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.65f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = { showSearch = !showSearch }) {
                Icon(Icons.Default.Search, contentDescription = "Search")
            }
            IconButton(onClick = { vm.toggleViewMode() }) {
                Icon(if (viewMode == ViewMode.LIST) Icons.Default.GridView else Icons.Default.ViewList, contentDescription = "View")
            }
            Box {
                IconButton(onClick = { showOverflowMenu = true }) {
                    Icon(Icons.Default.MoreVert, contentDescription = "More")
                }
                DropdownMenu(expanded = showOverflowMenu, onDismissRequest = { showOverflowMenu = false }) {
                    DropdownMenuItem(
                        text = { Text("New folder") },
                        leadingIcon = { Icon(Icons.Default.CreateNewFolder, null) },
                        onClick = { showOverflowMenu = false; showNewFolderDialog = true }
                    )
                    DropdownMenuItem(
                        text = { Text("Sort by...") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.Sort, null) },
                        onClick = { showOverflowMenu = false; showSortMenu = true }
                    )
                    DropdownMenuItem(
                        text = { Text(if (showHidden) "Hide hidden files" else "Show hidden files") },
                        leadingIcon = { Icon(if (showHidden) Icons.Default.VisibilityOff else Icons.Default.Visibility, null) },
                        onClick = { showOverflowMenu = false; vm.toggleShowHidden() }
                    )
                    DropdownMenuItem(
                        text = { Text("Bookmark folder") },
                        leadingIcon = { Icon(Icons.Default.BookmarkAdd, null) },
                        onClick = {
                            showOverflowMenu = false
                            vm.toggleBookmark(currentPath, currentPath.substringAfterLast('/').ifEmpty { providerName })
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Refresh") },
                        leadingIcon = { Icon(Icons.Default.Refresh, null) },
                        onClick = { showOverflowMenu = false; vm.refreshCurrentDirectory() }
                    )
                }
                DropdownMenu(expanded = showSortMenu, onDismissRequest = { showSortMenu = false }) {
                    SortField.entries.forEach { field ->
                        DropdownMenuItem(
                            text = { Text("${field.name} (Asc)") },
                            onClick = { vm.setSort(field, SortOrder.ASC); showSortMenu = false }
                        )
                        DropdownMenuItem(
                            text = { Text("${field.name} (Desc)") },
                            onClick = { vm.setSort(field, SortOrder.DESC); showSortMenu = false }
                        )
                    }
                }
            }
        }

        // CX Style Breadcrumb + Storage Quota Bar (e.g. "🏠 > Google Drive     15 GB / 5.5 TB")
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f))
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Default.Home,
                contentDescription = "Home",
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
            )
            Icon(
                Icons.Default.KeyboardArrowRight,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
            )
            Text(
                text = currentPath.substringAfterLast('/').ifBlank { providerName },
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            if (storageQuota.isNotBlank()) {
                Text(
                    text = storageQuota,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
                )
            }
        }
        HorizontalDivider(thickness = 0.5.dp)

        if (showSearch) {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { vm.searchFiles(it) },
                placeholder = { Text("Search files recursively...") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 6.dp)
            )
        }

        // Selection or Clipboard Toolbar
        if (selected.isNotEmpty() || clipboard != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceVariant)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (selected.isNotEmpty()) {
                    Text("${selected.size} selected", fontWeight = FontWeight.SemiBold, modifier = Modifier.weight(1f))
                    IconButton(onClick = { vm.selectAll() }) { Icon(Icons.Default.SelectAll, "Select All") }
                    IconButton(onClick = { vm.copySelectedToClipboard(false) }) { Icon(Icons.Default.ContentCopy, "Copy") }
                    IconButton(onClick = { vm.copySelectedToClipboard(true) }) { Icon(Icons.AutoMirrored.Filled.DriveFileMove, "Move") }
                    IconButton(onClick = { showZipDialog = true }) { Icon(Icons.Default.FolderZip, "Compress") }
                    if (selected.size == 1) {
                        val single = files.firstOrNull { it.path == selected.first() }
                        if (single != null) {
                            if (single.isDirectory && single.path !in lockedPaths) {
                                IconButton(onClick = { lockTarget = single }) {
                                    Icon(Icons.Default.Lock, "Kunci PIN", tint = CxColors.FolderAmber)
                                }
                            }
                            IconButton(onClick = { propertiesItem = single }) { Icon(Icons.Default.Info, "Properties") }
                            TextButton(onClick = { renameTarget = single }) { Text("Rename") }
                        }
                    }
                    IconButton(onClick = { vm.deleteSelected(false) }) {
                        Icon(Icons.Default.Delete, "Delete", tint = CxColors.VideoRed)
                    }
                } else if (clipboard != null) {
                    Text(
                        "Clipboard: ${clipboard!!.items.size} item(s) (${if (clipboard!!.isCut) "Move" else "Copy"})",
                        modifier = Modifier.weight(1f)
                    )
                    Button(onClick = { vm.pasteClipboardHere() }) {
                        Icon(Icons.Default.ContentPaste, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Paste Here")
                    }
                }
            }
        }

        if (isLoading) {
            LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
        }

        if (files.isEmpty() && !isLoading) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text("Folder is empty", color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
            }
        } else if (viewMode == ViewMode.LIST) {
            LazyColumn(
                modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surface)
            ) {
                items(files, key = { it.path }) { item ->
                    val isSelected = item.path in selected
                    val isLocked = item.isDirectory && item.path in lockedPaths
                    FileListRow(
                        item = item,
                        isSelected = isSelected,
                        isLocked = isLocked,
                        onClick = {
                            when {
                                selected.isNotEmpty() -> vm.toggleSelection(item.path)
                                isLocked -> unlockTarget = item
                                else -> vm.openItem(item)
                            }
                        },
                        onLongClick = { vm.toggleSelection(item.path) },
                        onToggleSelect = { vm.toggleSelection(item.path) },
                        onInfo = { propertiesItem = item }
                    )
                    HorizontalDivider(thickness = 0.5.dp, color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                }
            }
        } else {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 130.dp),
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(files, key = { it.path }) { item ->
                    val isSelected = item.path in selected
                    val isLocked = item.isDirectory && item.path in lockedPaths
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .tvFocusableClickable {
                                when {
                                    selected.isNotEmpty() -> vm.toggleSelection(item.path)
                                    isLocked -> unlockTarget = item
                                    else -> vm.openItem(item)
                                }
                            },
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                            else MaterialTheme.colorScheme.surface
                        )
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box {
                                FileCategoryIcon(item, modifier = Modifier.size(40.dp))
                                if (isLocked) {
                                    Icon(
                                        Icons.Default.Lock,
                                        contentDescription = "Locked",
                                        tint = CxColors.VideoRed,
                                        modifier = Modifier.size(16.dp).align(Alignment.BottomEnd)
                                    )
                                }
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(item.name, maxLines = 2, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodySmall)
                            Text(item.formattedSize(), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f))
                        }
                    }
                }
            }
        }
    }

    if (showNewFolderDialog) {
        var name by remember { mutableStateOf("") }
        var lockWithPin by remember { mutableStateOf(false) }
        var pin by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showNewFolderDialog = false },
            title = { Text("New Folder") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Folder name") }, singleLine = true)
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Kunci folder dengan PIN", modifier = Modifier.weight(1f))
                        Switch(checked = lockWithPin, onCheckedChange = { lockWithPin = it })
                    }
                    if (lockWithPin) {
                        OutlinedTextField(
                            value = pin,
                            onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pin = it },
                            label = { Text("PIN (4-6 digit)") },
                            singleLine = true,
                            visualTransformation = PasswordVisualTransformation()
                        )
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            vm.createFolder(name.trim(), if (lockWithPin) pin else null)
                        }
                        showNewFolderDialog = false
                    },
                    enabled = name.isNotBlank() && (!lockWithPin || pin.length >= 4)
                ) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showNewFolderDialog = false }) { Text("Cancel") } }
        )
    }

    lockTarget?.let { target ->
        var pin by remember(target) { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { lockTarget = null },
            title = { Text("Kunci Folder: ${target.name}") },
            text = {
                OutlinedTextField(
                    value = pin,
                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pin = it },
                    label = { Text("Masukkan PIN baru (4-6 digit)") },
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.lockFolderWithPin(target.path, pin)
                        vm.clearSelection()
                        lockTarget = null
                    },
                    enabled = pin.length >= 4
                ) { Text("Kunci") }
            },
            dismissButton = { TextButton(onClick = { lockTarget = null }) { Text("Batal") } }
        )
    }

    unlockTarget?.let { target ->
        var pin by remember(target) { mutableStateOf("") }
        var wrongPin by remember(target) { mutableStateOf(false) }
        AlertDialog(
            onDismissRequest = { unlockTarget = null },
            title = { Text("Folder Terkunci: ${target.name}") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedTextField(
                        value = pin,
                        onValueChange = {
                            if (it.length <= 6 && it.all(Char::isDigit)) {
                                pin = it
                                wrongPin = false
                            }
                        },
                        label = { Text("Masukkan PIN Folder") },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        isError = wrongPin
                    )
                    if (wrongPin) {
                        Text("PIN salah!", color = CxColors.VideoRed, style = MaterialTheme.typography.bodySmall)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        vm.verifyAndOpenLockedFolder(
                            item = target,
                            pin = pin,
                            onWrongPin = { wrongPin = true },
                            onSuccess = { unlockTarget = null }
                        )
                    },
                    enabled = pin.length >= 4
                ) { Text("Buka") }
            },
            dismissButton = {
                Row {
                    TextButton(
                        onClick = {
                            vm.removeFolderLock(
                                path = target.path,
                                pin = pin,
                                onWrongPin = { wrongPin = true },
                                onSuccess = { unlockTarget = null }
                            )
                        },
                        enabled = pin.length >= 4
                    ) { Text("Hapus Kunci") }
                    TextButton(onClick = { unlockTarget = null }) { Text("Batal") }
                }
            }
        )
    }

    if (showZipDialog) {
        var zipName by remember { mutableStateOf("Archive_${System.currentTimeMillis() % 10000}") }
        AlertDialog(
            onDismissRequest = { showZipDialog = false },
            title = { Text("Compress to ZIP") },
            text = {
                OutlinedTextField(value = zipName, onValueChange = { zipName = it }, label = { Text("Archive name") }, singleLine = true)
            },
            confirmButton = {
                Button(onClick = {
                    if (zipName.isNotBlank()) vm.compressSelected(zipName.trim())
                    showZipDialog = false
                }) { Text("Compress") }
            },
            dismissButton = { TextButton(onClick = { showZipDialog = false }) { Text("Cancel") } }
        )
    }

    renameTarget?.let { target ->
        var newName by remember(target) { mutableStateOf(target.name) }
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename") },
            text = { OutlinedTextField(value = newName, onValueChange = { newName = it }, singleLine = true) },
            confirmButton = {
                Button(onClick = {
                    if (newName.isNotBlank()) vm.renameItem(target, newName.trim())
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null }) { Text("Cancel") } }
        )
    }

    propertiesItem?.let { item ->
        var md5 by remember { mutableStateOf("Calculating...") }
        LaunchedEffect(item) {
            md5 = if (!item.isDirectory && item.providerId == "local") {
                runCatching { vm.localProvider.computeHash(item.path, "MD5") }.getOrDefault("N/A")
            } else "N/A (Remote or Folder)"
        }
        val fmt = remember { SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()) }
        AlertDialog(
            onDismissRequest = { propertiesItem = null },
            title = { Text("Properties") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Name: ${item.name}", fontWeight = FontWeight.SemiBold)
                    Text("Path: ${item.path}", style = MaterialTheme.typography.bodySmall)
                    Text("Size: ${item.formattedSize()} (${item.size} bytes)")
                    Text("Modified: ${fmt.format(Date(item.lastModified))}")
                    Text("MD5: $md5", style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { propertiesItem = null }) { Text("Close") } }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileListRow(
    item: FileItem,
    isSelected: Boolean,
    isLocked: Boolean = false,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onToggleSelect: () -> Unit,
    onInfo: () -> Unit
) {
    val fmt = remember { SimpleDateFormat("MMM dd, yyyy HH:mm", Locale.getDefault()) }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                if (isSelected) MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                else MaterialTheme.colorScheme.surface
            )
            .tvFocusableClickable(shape = RoundedCornerShape(0.dp), onClick = onClick)
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box {
            FileCategoryIcon(item, modifier = Modifier.size(36.dp))
            if (isLocked) {
                Icon(
                    Icons.Default.Lock,
                    contentDescription = "Locked",
                    tint = CxColors.VideoRed,
                    modifier = Modifier.size(14.dp).align(Alignment.BottomEnd)
                )
            }
        }
        Spacer(Modifier.width(16.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(item.name, fontWeight = FontWeight.Normal, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            val subtitle = if (item.isDirectory) {
                item.formattedSize()
            } else {
                "${item.formattedSize()}  •  ${if (item.lastModified > 0) fmt.format(Date(item.lastModified)) else ""}"
            }
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
        }
        IconButton(onClick = onToggleSelect) {
            Icon(
                if (isSelected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                contentDescription = "Select",
                tint = if (isSelected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface.copy(alpha = 0.45f)
            )
        }
    }
}

@Composable
fun FileCategoryIcon(item: FileItem, modifier: Modifier = Modifier) {
    val (icon, tint) = when (item.category) {
        FileCategory.FOLDER -> Icons.Default.Folder to CxColors.FolderAmber
        FileCategory.IMAGE -> Icons.Default.Image to CxColors.ImagePink
        FileCategory.VIDEO -> Icons.Default.VideoFile to CxColors.VideoRed
        FileCategory.AUDIO -> Icons.Default.AudioFile to CxColors.AudioPurple
        FileCategory.DOCUMENT -> Icons.Default.Description to CxColors.DocBlue
        FileCategory.ARCHIVE -> Icons.Default.FolderZip to CxColors.ArchiveOrange
        FileCategory.APK -> Icons.Default.Android to CxColors.AppGreen
        FileCategory.CODE -> Icons.Default.Code to CxColors.CloudTeal
        FileCategory.OTHER -> Icons.Default.InsertDriveFile to Color.Gray
    }
    Icon(icon, contentDescription = null, tint = tint, modifier = modifier)
}
