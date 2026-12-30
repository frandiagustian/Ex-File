package com.exfile.explorer.model

enum class SyncDirection(val label: String) {
    TWO_WAY("Two-Way Sync"),
    UPLOAD_ONLY("Upload Only (Local -> Remote)"),
    DOWNLOAD_ONLY("Download Only (Remote -> Local)"),
    MIRROR_REMOTE("Mirror Local -> Remote (Exact)")
}

enum class ConflictPolicy(val label: String) {
    KEEP_NEWER("Keep Newer File"),
    KEEP_BOTH("Keep Both (Rename Conflict)"),
    OVERWRITE_REMOTE("Local Always Wins"),
    OVERWRITE_LOCAL("Remote Always Wins"),
    SKIP("Skip Conflicted File")
}

enum class SyncStatus {
    IDLE, RUNNING, SUCCESS, PARTIAL_ERROR, FAILED
}

data class SyncPair(
    val id: String,
    val name: String,
    val localPath: String,
    val remoteAccountId: String,
    val remotePath: String,
    val direction: SyncDirection = SyncDirection.TWO_WAY,
    val conflictPolicy: ConflictPolicy = ConflictPolicy.KEEP_NEWER,
    val intervalMinutes: Int = 30,
    val wifiOnly: Boolean = true,
    val realTimeWatch: Boolean = false,
    val excludePatterns: String = "*.tmp,*.part,.DS_Store,Thumbs.db",
    val enabled: Boolean = true,
    val lastSyncTime: Long = 0L,
    val lastSyncStatus: SyncStatus = SyncStatus.IDLE,
    val lastSyncSummary: String = "Never synced"
)

data class SyncLogEntry(
    val id: Long = 0L,
    val syncPairId: String,
    val timestamp: Long,
    val action: String, // UPLOAD, DOWNLOAD, DELETE_LOCAL, DELETE_REMOTE, CONFLICT, ERROR
    val filePath: String,
    val details: String,
    val isError: Boolean = false
)

data class SyncProgress(
    val syncPairId: String,
    val isRunning: Boolean = false,
    val currentFile: String = "",
    val processedFiles: Int = 0,
    val totalFiles: Int = 0,
    val bytesTransferred: Long = 0L
)
