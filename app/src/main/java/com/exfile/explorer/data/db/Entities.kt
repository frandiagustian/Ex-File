package com.exfile.explorer.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "remote_accounts")
data class RemoteAccountEntity(
    @PrimaryKey val id: String,
    val name: String,
    val type: String,
    val host: String,
    val port: Int,
    val username: String,
    val passwordOrToken: String,
    val refreshToken: String,
    val shareOrBasePath: String,
    val useHttps: Boolean,
    val createdAt: Long
)

@Entity(tableName = "sync_pairs")
data class SyncPairEntity(
    @PrimaryKey val id: String,
    val name: String,
    val localPath: String,
    val remoteAccountId: String,
    val remotePath: String,
    val direction: String,
    val conflictPolicy: String,
    val intervalMinutes: Int,
    val wifiOnly: Boolean,
    val realTimeWatch: Boolean,
    val excludePatterns: String,
    val enabled: Boolean,
    val lastSyncTime: Long,
    val lastSyncStatus: String,
    val lastSyncSummary: String
)

@Entity(tableName = "sync_baselines")
data class SyncBaselineEntity(
    @PrimaryKey val key: String, // "$syncPairId::$relativePath"
    val syncPairId: String,
    val relativePath: String,
    val localSize: Long,
    val localModified: Long,
    val remoteSize: Long,
    val remoteModified: Long,
    val isDirectory: Boolean
)

@Entity(tableName = "sync_logs")
data class SyncLogEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val syncPairId: String,
    val timestamp: Long,
    val action: String,
    val filePath: String,
    val details: String,
    val isError: Boolean
)

@Entity(tableName = "bookmarks")
data class BookmarkEntity(
    @PrimaryKey val path: String,
    val name: String,
    val providerId: String,
    val addedAt: Long
)

@Entity(tableName = "recycle_bin")
data class RecycleBinEntity(
    @PrimaryKey val id: String,
    val originalPath: String,
    val trashPath: String,
    val name: String,
    val size: Long,
    val isDirectory: Boolean,
    val deletedAt: Long
)

@Entity(tableName = "locked_folders")
data class LockedFolderEntity(
    @PrimaryKey val path: String,
    val pinHash: String,
    val createdAt: Long
)
