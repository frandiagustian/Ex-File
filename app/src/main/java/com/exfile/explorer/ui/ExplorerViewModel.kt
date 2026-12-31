package com.exfile.explorer.ui

import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Environment
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.exfile.explorer.BuildConfig
import com.exfile.explorer.ExFileApplication
import com.exfile.explorer.data.db.BookmarkEntity
import com.exfile.explorer.data.db.RecycleBinEntity
import com.exfile.explorer.data.db.RemoteAccountEntity
import com.exfile.explorer.data.db.SyncLogEntity
import com.exfile.explorer.data.db.SyncPairEntity
import com.exfile.explorer.data.provider.FileProvider
import com.exfile.explorer.data.provider.ProviderFactory
import com.exfile.explorer.data.repository.InstalledAppInfo
import com.exfile.explorer.data.util.ArchiveUtils
import com.exfile.explorer.data.util.StorageAnalysisReport
import com.exfile.explorer.data.util.StorageAnalyzer
import com.exfile.explorer.model.ConflictPolicy
import com.exfile.explorer.model.FileCategory
import com.exfile.explorer.model.FileItem
import com.exfile.explorer.model.ProviderType
import com.exfile.explorer.model.RemoteAccount
import com.exfile.explorer.model.SortField
import com.exfile.explorer.model.SortOrder
import com.exfile.explorer.model.StorageVolumeInfo
import com.exfile.explorer.model.SyncDirection
import com.exfile.explorer.model.SyncProgress
import com.exfile.explorer.model.ViewMode
import com.exfile.explorer.network.PcAccessService
import com.exfile.explorer.sync.SyncScheduler
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID

enum class MainTab(val title: String) {
    LOCAL("LOCAL"),
    LIBRARY("LIBRARY"),
    NETWORK("NETWORK")
}

enum class SubScreen {
    NONE,
    FILE_BROWSER,
    STORAGE_ANALYZER,
    RECYCLE_BIN,
    APP_MANAGER,
    SYNC_MANAGER,
    CLOUD_WEB,
    SSH_TERMINAL,
    IMAGE_VIEWER,
    MEDIA_PLAYER,
    TEXT_EDITOR
}

data class ClipboardState(
    val items: List<FileItem>,
    val sourceProviderId: String,
    val isCut: Boolean
)

class ExplorerViewModel(application: Application) : AndroidViewModel(application) {
    private val app = application as ExFileApplication
    private val db = app.database
    val localProvider = app.localProvider

    val remoteAccounts = db.remoteAccountDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val syncPairs = db.syncPairDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val syncLogs = db.syncLogDao().observeRecent()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val bookmarks = db.bookmarkDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val recycleBinItems = db.recycleBinDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val lockedFolders = db.lockedFolderDao().observeAll()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val syncProgress: StateFlow<SyncProgress?> = app.syncEngine.progress
    val pcAccessRunning: StateFlow<Boolean> = PcAccessService.isRunning
    val pcAccessUrl: StateFlow<String?> = PcAccessService.serverUrl
    val pcAccessPin: StateFlow<String?> = PcAccessService.accessPin

    private val _darkTheme = MutableStateFlow(true) // Default dark for STB/TV comfort
    val darkTheme: StateFlow<Boolean> = _darkTheme

    private val _currentTab = MutableStateFlow(MainTab.LOCAL)
    val currentTab: StateFlow<MainTab> = _currentTab

    private val _subScreen = MutableStateFlow(SubScreen.NONE)
    val subScreen: StateFlow<SubScreen> = _subScreen

    private val _volumes = MutableStateFlow<List<StorageVolumeInfo>>(emptyList())
    val volumes: StateFlow<List<StorageVolumeInfo>> = _volumes

    private val _activeProviderId = MutableStateFlow("local")
    val activeProviderId: StateFlow<String> = _activeProviderId

    private val _activeProviderName = MutableStateFlow("Main Storage")
    val activeProviderName: StateFlow<String> = _activeProviderName

    private val _activeProviderSubtitle = MutableStateFlow("")
    val activeProviderSubtitle: StateFlow<String> = _activeProviderSubtitle

    private val _storageQuotaText = MutableStateFlow("")
    val storageQuotaText: StateFlow<String> = _storageQuotaText

    private val _currentPath = MutableStateFlow("")
    val currentPath: StateFlow<String> = _currentPath

    private val _files = MutableStateFlow<List<FileItem>>(emptyList())
    val files: StateFlow<List<FileItem>> = _files

    private val _isLoading = MutableStateFlow(false)
    val isLoading: StateFlow<Boolean> = _isLoading

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage

    private val _selectedPaths = MutableStateFlow<Set<String>>(emptySet())
    val selectedPaths: StateFlow<Set<String>> = _selectedPaths

    private val _clipboard = MutableStateFlow<ClipboardState?>(null)
    val clipboard: StateFlow<ClipboardState?> = _clipboard

    private val _sortField = MutableStateFlow(SortField.NAME)
    val sortField: StateFlow<SortField> = _sortField

    private val _sortOrder = MutableStateFlow(SortOrder.ASC)
    val sortOrder: StateFlow<SortOrder> = _sortOrder

    private val _viewMode = MutableStateFlow(ViewMode.LIST)
    val viewMode: StateFlow<ViewMode> = _viewMode

    private val _showHidden = MutableStateFlow(false)
    val showHidden: StateFlow<Boolean> = _showHidden

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery

    private val _analysisReport = MutableStateFlow<StorageAnalysisReport?>(null)
    val analysisReport: StateFlow<StorageAnalysisReport?> = _analysisReport

    private val _analysisProgress = MutableStateFlow<Pair<Int, String>?>(null)
    val analysisProgress: StateFlow<Pair<Int, String>?> = _analysisProgress

    private val directoryCache = mutableMapOf<String, List<FileItem>>()

    private val _installedApps = MutableStateFlow<List<InstalledAppInfo>>(emptyList())
    val installedApps: StateFlow<List<InstalledAppInfo>> = _installedApps

    private val _viewingFile = MutableStateFlow<FileItem?>(null)
    val viewingFile: StateFlow<FileItem?> = _viewingFile

    private val _editorContent = MutableStateFlow("")
    val editorContent: StateFlow<String> = _editorContent

    private val _activeCloudWebType = MutableStateFlow<ProviderType?>(null)
    val activeCloudWebType: StateFlow<ProviderType?> = _activeCloudWebType

    private val _activeCloudWebUrl = MutableStateFlow("https://drive.google.com")
    val activeCloudWebUrl: StateFlow<String> = _activeCloudWebUrl

    private val _isCloudWebLoginMode = MutableStateFlow(false)
    val isCloudWebLoginMode: StateFlow<Boolean> = _isCloudWebLoginMode

    private val _activeSshAccount = MutableStateFlow<RemoteAccount?>(null)
    val activeSshAccount: StateFlow<RemoteAccount?> = _activeSshAccount

    private val prefs = application.getSharedPreferences("exfile_prefs", Context.MODE_PRIVATE)
    private val _githubRepo = MutableStateFlow(prefs.getString("github_repo", "frandiagustian/Ex-File") ?: "frandiagustian/Ex-File")
    val githubRepo: StateFlow<String> = _githubRepo

    private val _updateInfo = MutableStateFlow<com.exfile.explorer.network.AppUpdateInfo?>(null)
    val updateInfo: StateFlow<com.exfile.explorer.network.AppUpdateInfo?> = _updateInfo

    private val _showUpdateDialog = MutableStateFlow(false)
    val showUpdateDialog: StateFlow<Boolean> = _showUpdateDialog

    private val _isCheckingUpdate = MutableStateFlow(false)
    val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate

    private val _updateDownloadProgress = MutableStateFlow<Pair<Long, Long>?>(null) // downloaded, total
    val updateDownloadProgress: StateFlow<Pair<Long, Long>?> = _updateDownloadProgress

    init {
        refreshVolumes()
        checkForUpdates(silent = true)
    }

    fun refreshVolumes() {
        _volumes.value = localProvider.getStorageVolumes()
    }

    fun toggleTheme() {
        _darkTheme.value = !_darkTheme.value
    }

    fun selectTab(tab: MainTab) {
        _currentTab.value = tab
        _subScreen.value = SubScreen.NONE
        _selectedPaths.value = emptySet()
    }

    fun openSubScreen(screen: SubScreen) {
        _subScreen.value = screen
    }

    fun navigateBack(): Boolean {
        if (_selectedPaths.value.isNotEmpty()) {
            _selectedPaths.value = emptySet()
            return true
        }
        when (_subScreen.value) {
            SubScreen.IMAGE_VIEWER, SubScreen.MEDIA_PLAYER, SubScreen.TEXT_EDITOR -> {
                _subScreen.value = SubScreen.FILE_BROWSER
                return true
            }
            SubScreen.FILE_BROWSER -> {
                val cur = _currentPath.value
                val root = if (_activeProviderId.value == "local") {
                    _volumes.value.firstOrNull { cur.startsWith(it.path) }?.path ?: Environment.getExternalStorageDirectory().absolutePath
                } else "/"
                if (cur == root || cur.isEmpty() || cur == "/") {
                    _subScreen.value = SubScreen.NONE
                    return true
                }
                val parent = cur.trimEnd('/').substringBeforeLast('/', "")
                val next = if (parent.isEmpty()) root else parent
                loadDirectory(_activeProviderId.value, _activeProviderName.value, next)
                return true
            }
            SubScreen.NONE -> return false
            else -> {
                _subScreen.value = SubScreen.NONE
                return true
            }
        }
    }

    fun openLocalDirectory(path: String, title: String = "Local Storage") {
        loadDirectory("local", title, path)
    }

    fun openRemoteAccount(account: RemoteAccountEntity) {
        val pType = runCatching { ProviderType.valueOf(account.type) }.getOrNull()
        if (pType == ProviderType.SSH) {
            _activeSshAccount.value = RemoteAccount(
                id = account.id,
                name = account.name,
                type = pType,
                host = account.host,
                port = account.port,
                username = account.username,
                passwordOrToken = com.exfile.explorer.security.SecureCrypto.decrypt(account.passwordOrToken),
                shareOrBasePath = account.shareOrBasePath,
                useHttps = account.useHttps,
                createdAt = account.createdAt
            )
            _subScreen.value = SubScreen.SSH_TERMINAL
            return
        }
        val startPath = when {
            account.host == "web" -> account.shareOrBasePath.ifBlank {
                pType?.let { com.exfile.explorer.ui.screens.cloudLoginUrlFor(it) } ?: "/"
            }
            account.type == ProviderType.SMB.name -> "/"
            else -> account.shareOrBasePath.ifBlank { "/" }
        }
        loadDirectory(account.id, account.name, startPath)
    }

    fun updateSshCredentials(
        accountId: String,
        host: String,
        port: Int,
        username: String,
        password: String
    ) {
        viewModelScope.launch {
            val existing = db.remoteAccountDao().getById(accountId)
            val updated = (existing ?: RemoteAccountEntity(
                id = accountId,
                name = "SSH",
                type = ProviderType.SSH.name,
                host = host.trim(),
                port = port,
                username = username.trim(),
                passwordOrToken = "",
                refreshToken = "",
                shareOrBasePath = "/",
                useHttps = false,
                createdAt = System.currentTimeMillis()
            )).copy(
                host = host.trim(),
                port = port,
                username = username.trim(),
                passwordOrToken = com.exfile.explorer.security.SecureCrypto.encrypt(password)
            )
            db.remoteAccountDao().upsert(updated)
            _activeSshAccount.value = RemoteAccount(
                id = updated.id,
                name = updated.name,
                type = ProviderType.SSH,
                host = updated.host,
                port = updated.port,
                username = updated.username,
                passwordOrToken = password,
                shareOrBasePath = updated.shareOrBasePath,
                useHttps = updated.useHttps,
                createdAt = updated.createdAt
            )
            _statusMessage.value = "Kredensial SSH diperbarui"
        }
    }

    fun openCloudInWeb(account: RemoteAccountEntity) {
        val pType = runCatching { ProviderType.valueOf(account.type) }.getOrNull() ?: return
        _activeCloudWebType.value = pType
        _activeCloudWebUrl.value = account.shareOrBasePath.ifBlank {
            com.exfile.explorer.ui.screens.cloudLoginUrlFor(pType)
        }
        _isCloudWebLoginMode.value = false
        _subScreen.value = SubScreen.CLOUD_WEB
    }

    fun openCloudWebLogin(type: ProviderType) {
        _activeCloudWebType.value = type
        _activeCloudWebUrl.value = com.exfile.explorer.ui.screens.cloudLoginUrlFor(type)
        _isCloudWebLoginMode.value = true
        _subScreen.value = SubScreen.CLOUD_WEB
    }

    fun saveCloudWebAccount(type: ProviderType, url: String, cookies: String) {
        val isTeraBoxApi = type == ProviderType.TERABOX && cookies.contains("ndus=")
        val entity = RemoteAccountEntity(
            id = UUID.randomUUID().toString(),
            name = type.displayName,
            type = type.name,
            host = if (isTeraBoxApi) "www.terabox.com" else "web",
            port = 443,
            username = "Web Account",
            passwordOrToken = com.exfile.explorer.security.SecureCrypto.encrypt(cookies),
            refreshToken = "",
            shareOrBasePath = if (isTeraBoxApi) "/" else url.ifBlank { com.exfile.explorer.ui.screens.cloudLoginUrlFor(type) },
            useHttps = true,
            createdAt = System.currentTimeMillis()
        )
        viewModelScope.launch {
            db.remoteAccountDao().upsert(entity)
            _isCloudWebLoginMode.value = false
            _statusMessage.value = "Akun ${type.displayName} tersambung"
            loadDirectory(entity.id, entity.name, entity.shareOrBasePath)
        }
    }

    fun notifyMessage(msg: String) {
        _statusMessage.value = msg
    }

    fun setGithubRepo(repo: String) {
        val clean = repo.trim()
        _githubRepo.value = clean
        prefs.edit().putString("github_repo", clean).apply()
    }

    fun openUpdateDialog() {
        _showUpdateDialog.value = true
        checkForUpdates(silent = false)
    }

    fun dismissUpdateDialog() {
        _showUpdateDialog.value = false
    }

    fun checkForUpdates(silent: Boolean = false) {
        viewModelScope.launch {
            _isCheckingUpdate.value = true
            com.exfile.explorer.network.AppUpdater.checkForUpdate(
                currentVersion = BuildConfig.VERSION_NAME,
                githubRepo = _githubRepo.value
            ).onSuccess { info ->
                _updateInfo.value = info
                if (info != null) {
                    _showUpdateDialog.value = true
                } else if (!silent) {
                    _statusMessage.value = "Aplikasi sudah versi terbaru (v${BuildConfig.VERSION_NAME})"
                }
            }.onFailure { err ->
                if (!silent) {
                    _statusMessage.value = "Cek update gagal: ${err.message}"
                }
            }
            _isCheckingUpdate.value = false
        }
    }

    fun downloadAndInstallUpdate() {
        val info = _updateInfo.value ?: return
        if (info.downloadUrl.isBlank()) {
            runCatching {
                app.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(info.htmlUrl)).apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                })
            }
            return
        }
        viewModelScope.launch {
            _updateDownloadProgress.value = 0L to info.assetSizeBytes.coerceAtLeast(1L)
            com.exfile.explorer.network.AppUpdater.downloadUpdateApk(
                context = app,
                downloadUrl = info.downloadUrl,
                version = info.latestVersion,
                onProgress = { downloaded, total ->
                    _updateDownloadProgress.value = downloaded to total
                }
            ).onSuccess { apkFile ->
                _updateDownloadProgress.value = null
                _showUpdateDialog.value = false
                com.exfile.explorer.network.AppUpdater.installApk(app, apkFile)
            }.onFailure { err ->
                _updateDownloadProgress.value = null
                _statusMessage.value = "Download update gagal: ${err.message}"
            }
        }
    }

    fun loadDirectory(providerId: String, providerName: String, path: String, forceRefresh: Boolean = false) {
        _activeProviderId.value = providerId
        _activeProviderName.value = providerName
        _currentPath.value = path
        _subScreen.value = SubScreen.FILE_BROWSER
        _selectedPaths.value = emptySet()
        _searchQuery.value = ""

        val cacheKey = "$providerId::$path"
        if (!forceRefresh) {
            directoryCache[cacheKey]?.let { cached ->
                _files.value = applyFilterAndSort(cached)
            }
        }

        viewModelScope.launch {
            _isLoading.value = true
            val provider = resolveProvider(providerId)
            updateQuotaAndSubtitle(providerId, provider, path)
            val result = provider?.listFiles(path) ?: Result.failure(IllegalStateException("Provider not found"))
            result.onSuccess { list ->
                directoryCache[cacheKey] = list
                _files.value = applyFilterAndSort(list)
            }.onFailure { err ->
                _statusMessage.value = "Error: ${err.message}"
                if (directoryCache[cacheKey] == null) _files.value = emptyList()
            }
            _isLoading.value = false
        }
    }

    private suspend fun updateQuotaAndSubtitle(providerId: String, provider: FileProvider?, path: String) {
        if (providerId == "local") {
            val vol = _volumes.value.firstOrNull { path.startsWith(it.path) } ?: _volumes.value.firstOrNull()
            _activeProviderSubtitle.value = path
            _storageQuotaText.value = if (vol != null && vol.totalBytes > 0) {
                val used = android.text.format.Formatter.formatShortFileSize(app, vol.usedBytes)
                val total = android.text.format.Formatter.formatShortFileSize(app, vol.totalBytes)
                "$used / $total"
            } else ""
        } else if (provider is com.exfile.explorer.data.provider.GoogleDriveProvider) {
            val info = provider.getAccountAndQuota()
            if (info != null) {
                val (email, quota) = info
                _activeProviderSubtitle.value = email.ifBlank { path }
                val (usage, limit) = quota
                _storageQuotaText.value = if (limit > 0) {
                    val used = android.text.format.Formatter.formatShortFileSize(app, usage)
                    val total = android.text.format.Formatter.formatShortFileSize(app, limit)
                    "$used / $total"
                } else ""
            } else {
                _activeProviderSubtitle.value = path
                _storageQuotaText.value = ""
            }
        } else {
            val acc = db.remoteAccountDao().getById(providerId)
            _activeProviderSubtitle.value = acc?.username?.ifBlank { path } ?: path
            _storageQuotaText.value = ""
        }
    }

    fun refreshCurrentDirectory() {
        if (_subScreen.value == SubScreen.FILE_BROWSER) {
            loadDirectory(_activeProviderId.value, _activeProviderName.value, _currentPath.value, forceRefresh = true)
        }
    }

    fun openLibraryCategory(category: FileCategory, title: String) {
        _activeProviderId.value = "library"
        _activeProviderName.value = title
        _currentPath.value = title
        _subScreen.value = SubScreen.FILE_BROWSER
        viewModelScope.launch {
            _isLoading.value = true
            val locked = lockedFolders.value.map { it.path }.toSet()
            val list = app.libraryRepository.getLibraryFiles(category, excludedDirs = locked)
            _files.value = applyFilterAndSort(list)
            _isLoading.value = false
        }
    }

    fun openRecentFiles() {
        _activeProviderId.value = "library"
        _activeProviderName.value = "New Files (7 Days)"
        _currentPath.value = "Recent"
        _subScreen.value = SubScreen.FILE_BROWSER
        viewModelScope.launch {
            _isLoading.value = true
            val locked = lockedFolders.value.map { it.path }.toSet()
            _files.value = app.libraryRepository.getRecentFiles(excludedDirs = locked)
            _isLoading.value = false
        }
    }

    fun searchFiles(query: String) {
        _searchQuery.value = query
        if (_activeProviderId.value == "local" && query.length >= 2) {
            viewModelScope.launch {
                _isLoading.value = true
                val locked = lockedFolders.value.map { it.path }.toSet()
                val found = localProvider.searchRecursive(_currentPath.value, query, excludedDirs = locked)
                _files.value = applyFilterAndSort(found)
                _isLoading.value = false
            }
        } else if (query.isEmpty()) {
            refreshCurrentDirectory()
        }
    }

    fun setSort(field: SortField, order: SortOrder) {
        _sortField.value = field
        _sortOrder.value = order
        _files.value = applyFilterAndSort(_files.value)
    }

    fun toggleViewMode() {
        _viewMode.value = if (_viewMode.value == ViewMode.LIST) ViewMode.GRID else ViewMode.LIST
    }

    fun toggleShowHidden() {
        _showHidden.value = !_showHidden.value
        refreshCurrentDirectory()
    }

    fun toggleSelection(path: String) {
        val current = _selectedPaths.value.toMutableSet()
        if (current.contains(path)) current.remove(path) else current.add(path)
        _selectedPaths.value = current
    }

    fun selectAll() {
        _selectedPaths.value = _files.value.map { it.path }.toSet()
    }

    fun clearSelection() {
        _selectedPaths.value = emptySet()
    }

    fun copySelectedToClipboard(isCut: Boolean) {
        val selected = _files.value.filter { it.path in _selectedPaths.value }
        if (selected.isNotEmpty()) {
            _clipboard.value = ClipboardState(selected, _activeProviderId.value, isCut)
            _selectedPaths.value = emptySet()
            _statusMessage.value = "${selected.size} item(s) ready to ${if (isCut) "move" else "paste"}"
        }
    }

    fun pasteClipboardHere() {
        val clip = _clipboard.value ?: return
        val destProviderId = _activeProviderId.value
        val destPath = _currentPath.value
        if (destProviderId == "library") return

        viewModelScope.launch {
            _isLoading.value = true
            var count = 0
            val srcProvider = resolveProvider(clip.sourceProviderId)
            val dstProvider = resolveProvider(destProviderId)
            if (srcProvider != null && dstProvider != null) {
                for (item in clip.items) {
                    runCatching {
                        if (clip.sourceProviderId == "local" && destProviderId == "local") {
                            if (clip.isCut) localProvider.moveLocal(item.path, destPath).getOrThrow()
                            else localProvider.copyLocal(item.path, destPath).getOrThrow()
                        } else if (!item.isDirectory) {
                            srcProvider.openInputStream(item.path).getOrThrow().use { input ->
                                dstProvider.uploadFromStream(destPath, item.name, input, item.size).getOrThrow()
                            }
                            if (clip.isCut) {
                                srcProvider.delete(item.path, false)
                            }
                        }
                        count++
                    }.onFailure {
                        _statusMessage.value = "Failed on ${item.name}: ${it.message}"
                    }
                }
            }
            if (clip.isCut) _clipboard.value = null
            _statusMessage.value = "Completed $count item(s)"
            refreshCurrentDirectory()
        }
    }

    fun createFolder(name: String, pin: String? = null) {
        viewModelScope.launch {
            val provider = resolveProvider(_activeProviderId.value) ?: return@launch
            provider.createDirectory(_currentPath.value, name)
                .onSuccess { created ->
                    if (!pin.isNullOrBlank()) {
                        applyFolderNoMedia(created.path, hideFromGallery = true)
                        db.lockedFolderDao().upsert(
                            com.exfile.explorer.data.db.LockedFolderEntity(
                                path = created.path,
                                pinHash = com.exfile.explorer.security.SecureCrypto.hashPin(pin.trim()),
                                createdAt = System.currentTimeMillis()
                            )
                        )
                        _statusMessage.value = "Folder terkunci '$name' dibuat"
                    }
                    refreshCurrentDirectory()
                }
                .onFailure { _statusMessage.value = "Error: ${it.message}" }
        }
    }

    fun lockFolderWithPin(path: String, pin: String) {
        if (pin.trim().length < 4) {
            _statusMessage.value = "PIN minimal 4 digit"
            return
        }
        viewModelScope.launch {
            applyFolderNoMedia(path, hideFromGallery = true)
            db.lockedFolderDao().upsert(
                com.exfile.explorer.data.db.LockedFolderEntity(
                    path = path,
                    pinHash = com.exfile.explorer.security.SecureCrypto.hashPin(pin.trim()),
                    createdAt = System.currentTimeMillis()
                )
            )
            _statusMessage.value = "Folder dikunci & disembunyikan dari Galeri"
        }
    }

    fun verifyAndOpenLockedFolder(
        item: FileItem,
        pin: String,
        onWrongPin: () -> Unit,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            val entity = db.lockedFolderDao().getByPath(item.path)
            val hash = com.exfile.explorer.security.SecureCrypto.hashPin(pin.trim())
            if (entity == null || entity.pinHash == hash) {
                onSuccess()
                openItem(item)
            } else {
                onWrongPin()
            }
        }
    }

    fun removeFolderLock(
        path: String,
        pin: String,
        onWrongPin: () -> Unit,
        onSuccess: () -> Unit
    ) {
        viewModelScope.launch {
            val entity = db.lockedFolderDao().getByPath(path)
            val hash = com.exfile.explorer.security.SecureCrypto.hashPin(pin.trim())
            if (entity == null || entity.pinHash == hash) {
                applyFolderNoMedia(path, hideFromGallery = false)
                db.lockedFolderDao().deleteByPath(path)
                _statusMessage.value = "Kunci PIN folder dihapus"
                onSuccess()
            } else {
                onWrongPin()
            }
        }
    }

    private fun applyFolderNoMedia(folderPath: String, hideFromGallery: Boolean) {
        runCatching {
            val dir = File(folderPath)
            if (!dir.exists() || !dir.isDirectory) return
            val nomedia = File(dir, ".nomedia")
            if (hideFromGallery) {
                if (!nomedia.exists()) nomedia.createNewFile()
            } else {
                if (nomedia.exists()) nomedia.delete()
            }
            android.media.MediaScannerConnection.scanFile(
                app,
                arrayOf(dir.absolutePath, nomedia.absolutePath),
                null,
                null
            )
        }
    }

    fun createNewFile(name: String) {
        if (_activeProviderId.value != "local") return
        viewModelScope.launch {
            localProvider.createFile(_currentPath.value, name)
                .onSuccess { refreshCurrentDirectory() }
                .onFailure { _statusMessage.value = "Error: ${it.message}" }
        }
    }

    fun renameItem(item: FileItem, newName: String) {
        viewModelScope.launch {
            val provider = resolveProvider(_activeProviderId.value) ?: return@launch
            provider.rename(item.path, newName)
                .onSuccess { refreshCurrentDirectory() }
                .onFailure { _statusMessage.value = "Rename failed: ${it.message}" }
        }
    }

    fun deleteSelected(permanent: Boolean = false) {
        val selected = _files.value.filter { it.path in _selectedPaths.value }
        viewModelScope.launch {
            val provider = resolveProvider(_activeProviderId.value) ?: return@launch
            for (item in selected) {
                if (_activeProviderId.value == "local" && !permanent) {
                    localProvider.moveToRecycleBin(item.path)
                } else {
                    provider.delete(item.path, item.isDirectory)
                }
            }
            _selectedPaths.value = emptySet()
            refreshCurrentDirectory()
        }
    }

    fun compressSelected(zipName: String) {
        if (_activeProviderId.value != "local") return
        val selected = _selectedPaths.value.toList()
        if (selected.isEmpty()) return
        val outPath = "${_currentPath.value.trimEnd('/')}/${zipName.removeSuffix(".zip")}.zip"
        viewModelScope.launch {
            _isLoading.value = true
            ArchiveUtils.compressToZip(selected, outPath)
                .onSuccess {
                    _statusMessage.value = "Created ${it.name}"
                    _selectedPaths.value = emptySet()
                    refreshCurrentDirectory()
                }
                .onFailure { _statusMessage.value = "Zip failed: ${it.message}" }
            _isLoading.value = false
        }
    }

    fun extractZip(item: FileItem) {
        if (_activeProviderId.value != "local") return
        val destDir = "${_currentPath.value.trimEnd('/')}/${item.name.substringBeforeLast('.')}"
        viewModelScope.launch {
            _isLoading.value = true
            ArchiveUtils.extractZip(item.path, destDir)
                .onSuccess {
                    _statusMessage.value = "Extracted to ${it.name}"
                    refreshCurrentDirectory()
                }
                .onFailure { _statusMessage.value = "Extract failed: ${it.message}" }
            _isLoading.value = false
        }
    }

    fun toggleBookmark(path: String, name: String) {
        viewModelScope.launch {
            db.bookmarkDao().upsert(BookmarkEntity(path, name, _activeProviderId.value, System.currentTimeMillis()))
            _statusMessage.value = "Bookmarked $name"
        }
    }

    fun removeBookmark(path: String) {
        viewModelScope.launch { db.bookmarkDao().deleteByPath(path) }
    }

    fun restoreRecycleItem(item: RecycleBinEntity) {
        viewModelScope.launch {
            localProvider.restoreFromRecycleBin(item)
            _statusMessage.value = "Restored ${item.name}"
        }
    }

    fun emptyRecycleBin() {
        viewModelScope.launch {
            localProvider.emptyRecycleBin()
            _statusMessage.value = "Recycle Bin emptied"
        }
    }

    fun runStorageAnalysis(targetPath: String? = null, forceRefresh: Boolean = false) {
        refreshVolumes()
        val root = targetPath ?: _volumes.value.firstOrNull()?.path ?: Environment.getExternalStorageDirectory().absolutePath
        _subScreen.value = SubScreen.STORAGE_ANALYZER
        val existing = _analysisReport.value
        if (!forceRefresh && existing != null && existing.rootPath == root) {
            return
        }
        viewModelScope.launch {
            _isLoading.value = true
            _analysisProgress.value = 0 to "Mempersiapkan..."
            val apps = app.libraryRepository.getInstalledApps(includeSystem = false)
            _installedApps.value = apps
            _analysisReport.value = StorageAnalyzer.analyze(
                rootPath = root,
                installedApps = apps,
                onProgress = { count, name ->
                    _analysisProgress.value = count to name
                }
            )
            _analysisProgress.value = null
            _isLoading.value = false
        }
    }

    fun cleanCacheFiles() {
        val report = _analysisReport.value ?: return
        val targets = report.cacheFiles.map { it.path }.toSet()
        if (targets.isEmpty()) return
        viewModelScope.launch {
            val count = StorageAnalyzer.deletePaths(targets.toList())
            removePathsFromReport(targets)
            _statusMessage.value = "Berhasil membersihkan $count file cache"
        }
    }

    fun cleanDuplicateFiles() {
        val report = _analysisReport.value ?: return
        val dupPaths = report.duplicateGroups.flatMap { group -> group.drop(1).map { it.path } }.toSet()
        if (dupPaths.isEmpty()) return
        viewModelScope.launch {
            val count = StorageAnalyzer.deletePaths(dupPaths.toList())
            removePathsFromReport(dupPaths)
            _statusMessage.value = "Berhasil menghapus $count file duplikat"
        }
    }

    fun deleteAnalyzedFile(path: String) {
        viewModelScope.launch {
            StorageAnalyzer.deletePaths(listOf(path))
            removePathsFromReport(setOf(path))
            _statusMessage.value = "File dihapus"
        }
    }

    private fun removePathsFromReport(deletedPaths: Set<String>) {
        val r = _analysisReport.value ?: return
        val remainingCache = r.cacheFiles.filterNot { it.path in deletedPaths }
        val remainingLarge = r.largeFiles.filterNot { it.path in deletedPaths }
        val remainingGroups = r.duplicateGroups
            .map { g -> g.filterNot { it.path in deletedPaths } }
            .filter { it.size > 1 }
        val removedBytes = (r.cacheFiles.filter { it.path in deletedPaths } +
            r.largeFiles.filter { it.path in deletedPaths } +
            r.duplicateGroups.flatten().filter { it.path in deletedPaths })
            .distinctBy { it.path }
            .sumOf { it.size }

        _analysisReport.value = r.copy(
            totalScannedBytes = (r.totalScannedBytes - removedBytes).coerceAtLeast(0L),
            cacheFiles = remainingCache,
            cacheBytes = remainingCache.sumOf { it.size },
            largeFiles = remainingLarge,
            duplicateGroups = remainingGroups,
            duplicateWasteBytes = remainingGroups.sumOf { g -> g.drop(1).sumOf { it.size } }
        )
    }

    fun openAppManager(includeSystem: Boolean = false) {
        _subScreen.value = SubScreen.APP_MANAGER
        viewModelScope.launch {
            _isLoading.value = true
            _installedApps.value = app.libraryRepository.getInstalledApps(includeSystem)
            _isLoading.value = false
        }
    }

    fun backupAppApk(info: InstalledAppInfo) {
        val dest = File(Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS), "ExFile_Backups").absolutePath
        viewModelScope.launch {
            app.libraryRepository.backupApk(info, dest)
                .onSuccess { _statusMessage.value = "Backed up to ${it.absolutePath}" }
                .onFailure { _statusMessage.value = "Backup failed: ${it.message}" }
        }
    }

    fun openItem(item: FileItem) {
        if (item.isDirectory) {
            loadDirectory(
                if (_activeProviderId.value == "library") "local" else _activeProviderId.value,
                _activeProviderName.value,
                item.path
            )
            return
        }
        val isLocal = item.providerId == "local" || item.providerId == "library"
        if (!isLocal) {
            viewModelScope.launch {
                _isLoading.value = true
                val provider = resolveProvider(item.providerId)
                val cacheDir = File(app.cacheDir, "remote_preview").apply { mkdirs() }
                val cachedFile = File(cacheDir, item.name.ifBlank { "preview_${System.currentTimeMillis()}" })
                val res = if (provider != null) {
                    runCatching {
                        java.io.FileOutputStream(cachedFile).use { fos ->
                            provider.downloadToStream(item.path, fos).getOrThrow()
                        }
                        cachedFile
                    }
                } else Result.failure(IllegalStateException("Provider tidak ditemukan"))
                _isLoading.value = false

                res.onSuccess { localCopy ->
                    openLocalFileItem(item.copy(path = localCopy.absolutePath, providerId = "local"))
                }.onFailure { err ->
                    _statusMessage.value = "Gagal membuka file cloud: ${err.message}"
                }
            }
            return
        }
        openLocalFileItem(item)
    }

    private fun openLocalFileItem(item: FileItem) {
        when (item.category) {
            FileCategory.IMAGE -> {
                _viewingFile.value = item
                _subScreen.value = SubScreen.IMAGE_VIEWER
            }
            FileCategory.VIDEO, FileCategory.AUDIO -> {
                _viewingFile.value = item
                _subScreen.value = SubScreen.MEDIA_PLAYER
            }
            FileCategory.CODE, FileCategory.DOCUMENT -> {
                if (item.extension in setOf("txt", "md", "json", "xml", "kt", "java", "py", "js", "html", "css", "sh", "yml", "yaml", "ini", "conf", "log", "csv")) {
                    viewModelScope.launch {
                        _viewingFile.value = item
                        _editorContent.value = runCatching { File(item.path).readText() }.getOrDefault("Unable to read file")
                        _subScreen.value = SubScreen.TEXT_EDITOR
                    }
                } else {
                    openWithSystemIntent(item)
                }
            }
            FileCategory.ARCHIVE -> {
                if (item.extension == "zip") extractZip(item) else openWithSystemIntent(item)
            }
            else -> openWithSystemIntent(item)
        }
    }

    private fun openWithSystemIntent(item: FileItem) {
        runCatching {
            val file = File(item.path)
            val uri = androidx.core.content.FileProvider.getUriForFile(app, "${app.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, item.mimeType.ifBlank { "*/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            app.startActivity(intent)
        }.onFailure {
            _statusMessage.value = "Tidak ada aplikasi untuk membuka ${item.name}"
        }
    }

    fun saveEditorContent(newText: String) {
        val file = _viewingFile.value ?: return
        viewModelScope.launch {
            runCatching { File(file.path).writeText(newText) }
                .onSuccess {
                    _editorContent.value = newText
                    _statusMessage.value = "Saved ${file.name}"
                }
                .onFailure { _statusMessage.value = "Save failed: ${it.message}" }
        }
    }

    fun saveRemoteAccount(
        name: String,
        type: ProviderType,
        host: String,
        port: Int,
        username: String,
        passwordOrToken: String,
        shareOrBasePath: String,
        useHttps: Boolean,
        refreshToken: String = ""
    ) {
        val entity = RemoteAccountEntity(
            id = UUID.randomUUID().toString(),
            name = name.ifBlank { type.displayName },
            type = type.name,
            host = host.trim(),
            port = port,
            username = username.trim(),
            passwordOrToken = com.exfile.explorer.security.SecureCrypto.encrypt(passwordOrToken),
            refreshToken = com.exfile.explorer.security.SecureCrypto.encrypt(refreshToken),
            shareOrBasePath = shareOrBasePath.ifBlank { "/" },
            useHttps = useHttps,
            createdAt = System.currentTimeMillis()
        )
        viewModelScope.launch {
            db.remoteAccountDao().upsert(entity)
            _statusMessage.value = "Added ${entity.name}"
        }
    }

    suspend fun testRemoteConnection(
        type: ProviderType,
        host: String,
        port: Int,
        username: String,
        passwordOrToken: String,
        shareOrBasePath: String,
        useHttps: Boolean
    ): Result<String> {
        val account = RemoteAccount(
            id = "test",
            name = type.displayName,
            type = type,
            host = host.trim(),
            port = port,
            username = username.trim(),
            passwordOrToken = passwordOrToken,
            shareOrBasePath = shareOrBasePath.ifBlank { "/" },
            useHttps = useHttps
        )
        return ProviderFactory.create(account).testConnection()
    }

    fun startGoogleDriveSignIn(displayName: String = "Google Drive") {
        viewModelScope.launch {
            com.exfile.explorer.data.provider.OAuthHelper.launchGoogleLoopbackLogin(
                context = app,
                displayName = displayName,
                onCodeReceived = { code, req ->
                    viewModelScope.launch {
                        _isLoading.value = true
                        com.exfile.explorer.data.provider.OAuthHelper.exchangeCodeForToken(code, req)
                            .onSuccess { tokens ->
                                val tempAcc = RemoteAccount(
                                    id = UUID.randomUUID().toString(),
                                    name = displayName,
                                    type = ProviderType.GOOGLE_DRIVE,
                                    passwordOrToken = tokens.accessToken,
                                    refreshToken = tokens.refreshToken
                                )
                                val email = com.exfile.explorer.data.provider.GoogleDriveProvider(tempAcc)
                                    .getAccountAndQuota()?.first.orEmpty()
                                val entity = RemoteAccountEntity(
                                    id = tempAcc.id,
                                    name = displayName,
                                    type = ProviderType.GOOGLE_DRIVE.name,
                                    host = "",
                                    port = 443,
                                    username = email,
                                    passwordOrToken = com.exfile.explorer.security.SecureCrypto.encrypt(tokens.accessToken),
                                    refreshToken = com.exfile.explorer.security.SecureCrypto.encrypt(tokens.refreshToken),
                                    shareOrBasePath = "/",
                                    useHttps = true,
                                    createdAt = System.currentTimeMillis()
                                )
                                db.remoteAccountDao().upsert(entity)
                                _statusMessage.value = "Google Drive ($email) tersambung!"
                                loadDirectory(entity.id, entity.name, "/")
                            }
                            .onFailure { err ->
                                _statusMessage.value = "Login Google Drive gagal: ${err.message}"
                            }
                        _isLoading.value = false
                    }
                },
                onError = { err ->
                    _statusMessage.value = "Login Google Drive dibatalkan: $err"
                }
            )
        }
    }

    fun startDropboxSignIn(displayName: String = "Dropbox") {
        com.exfile.explorer.data.provider.OAuthHelper.launchBrowserLogin(
            context = app,
            type = ProviderType.DROPBOX,
            displayName = displayName,
            clientId = com.exfile.explorer.data.provider.OAuthHelper.DEFAULT_DROPBOX_CLIENT_ID,
            clientSecret = com.exfile.explorer.data.provider.OAuthHelper.DEFAULT_DROPBOX_CLIENT_SECRET
        )
    }

    fun handleOAuthRedirect(uri: Uri) {
        if (uri.scheme != "exfile" || uri.host != "oauth2callback") return
        val code = uri.getQueryParameter("code")
        val error = uri.getQueryParameter("error")
        val pending = com.exfile.explorer.data.provider.OAuthHelper.pendingRequest
        if (!error.isNullOrBlank()) {
            _statusMessage.value = "Cloud sign-in cancelled: $error"
            return
        }
        if (code.isNullOrBlank() || pending == null) return
        com.exfile.explorer.data.provider.OAuthHelper.pendingRequest = null
        viewModelScope.launch {
            _isLoading.value = true
            com.exfile.explorer.data.provider.OAuthHelper.exchangeCodeForToken(code, pending)
                .onSuccess { tokens ->
                    val entity = RemoteAccountEntity(
                        id = UUID.randomUUID().toString(),
                        name = pending.displayName,
                        type = pending.type.name,
                        host = "",
                        port = 443,
                        username = "",
                        passwordOrToken = com.exfile.explorer.security.SecureCrypto.encrypt(tokens.accessToken),
                        refreshToken = com.exfile.explorer.security.SecureCrypto.encrypt(tokens.refreshToken),
                        shareOrBasePath = "/",
                        useHttps = true,
                        createdAt = System.currentTimeMillis()
                    )
                    db.remoteAccountDao().upsert(entity)
                    _statusMessage.value = "Signed in to ${pending.type.displayName}"
                    loadDirectory(entity.id, entity.name, "/")
                }
                .onFailure { err ->
                    _statusMessage.value = "OAuth failed: ${err.message}"
                }
            _isLoading.value = false
        }
    }

    fun deleteRemoteAccount(id: String) {
        viewModelScope.launch { db.remoteAccountDao().deleteById(id) }
    }

    fun saveSyncPair(
        name: String,
        localPath: String,
        remoteAccountId: String,
        remotePath: String,
        direction: SyncDirection,
        conflictPolicy: ConflictPolicy,
        intervalMinutes: Int,
        wifiOnly: Boolean,
        excludePatterns: String
    ) {
        val id = UUID.randomUUID().toString()
        val entity = SyncPairEntity(
            id = id,
            name = name.ifBlank { "Sync Job" },
            localPath = localPath,
            remoteAccountId = remoteAccountId,
            remotePath = remotePath.ifBlank { "/" },
            direction = direction.name,
            conflictPolicy = conflictPolicy.name,
            intervalMinutes = intervalMinutes,
            wifiOnly = wifiOnly,
            realTimeWatch = false,
            excludePatterns = excludePatterns,
            enabled = true,
            lastSyncTime = 0L,
            lastSyncStatus = "IDLE",
            lastSyncSummary = "Scheduled every ${intervalMinutes}m"
        )
        viewModelScope.launch {
            db.syncPairDao().upsert(entity)
            SyncScheduler.schedulePair(app, id, intervalMinutes, wifiOnly, true)
            _statusMessage.value = "Sync rule '${entity.name}' created"
        }
    }

    fun triggerSyncNow(pairId: String) {
        viewModelScope.launch {
            app.syncEngine.runSync(pairId)
                .onSuccess { _statusMessage.value = "Sync done: $it" }
                .onFailure { _statusMessage.value = "Sync failed: ${it.message}" }
        }
    }

    fun toggleSyncPairEnabled(pair: SyncPairEntity) {
        val updated = pair.copy(enabled = !pair.enabled)
        viewModelScope.launch {
            db.syncPairDao().upsert(updated)
            SyncScheduler.schedulePair(app, updated.id, updated.intervalMinutes, updated.wifiOnly, updated.enabled)
        }
    }

    fun deleteSyncPair(id: String) {
        viewModelScope.launch {
            SyncScheduler.schedulePair(app, id, 30, true, false)
            db.syncPairDao().deleteById(id)
            db.syncBaselineDao().deleteForPair(id)
        }
    }

    fun togglePcAccess(port: Int = 8080) {
        val intent = Intent(app, PcAccessService::class.java).apply {
            action = if (pcAccessRunning.value) PcAccessService.ACTION_STOP else PcAccessService.ACTION_START
            putExtra(PcAccessService.EXTRA_PORT, port)
        }
        if (pcAccessRunning.value) {
            app.startService(intent)
        } else {
            ContextCompat.startForegroundService(app, intent)
        }
    }

    fun clearStatusMessage() {
        _statusMessage.value = null
    }

    private suspend fun resolveProvider(id: String): FileProvider? {
        if (id == "local") return localProvider
        val acc = db.remoteAccountDao().getById(id) ?: return null
        return ProviderFactory.create(
            RemoteAccount(
                id = acc.id,
                name = acc.name,
                type = ProviderType.valueOf(acc.type),
                host = acc.host,
                port = acc.port,
                username = acc.username,
                passwordOrToken = com.exfile.explorer.security.SecureCrypto.decrypt(acc.passwordOrToken),
                refreshToken = com.exfile.explorer.security.SecureCrypto.decrypt(acc.refreshToken),
                shareOrBasePath = acc.shareOrBasePath,
                useHttps = acc.useHttps,
                createdAt = acc.createdAt
            ),
            context = app
        )
    }

    private fun applyFilterAndSort(items: List<FileItem>): List<FileItem> {
        val filtered = if (_showHidden.value) items else items.filter { !it.isHidden }
        val comparator = when (_sortField.value) {
            SortField.NAME -> compareBy<FileItem> { !it.isDirectory }.thenBy { it.name.lowercase() }
            SortField.SIZE -> compareBy<FileItem> { !it.isDirectory }.thenBy { it.size }
            SortField.DATE -> compareBy<FileItem> { !it.isDirectory }.thenBy { it.lastModified }
            SortField.TYPE -> compareBy<FileItem> { !it.isDirectory }.thenBy { it.extension }.thenBy { it.name.lowercase() }
        }
        val sorted = filtered.sortedWith(comparator)
        return if (_sortOrder.value == SortOrder.DESC) {
            val dirs = sorted.filter { it.isDirectory }.reversed()
            val files = sorted.filter { !it.isDirectory }.reversed()
            dirs + files
        } else sorted
    }
}
