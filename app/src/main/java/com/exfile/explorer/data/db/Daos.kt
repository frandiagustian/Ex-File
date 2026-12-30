package com.exfile.explorer.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface RemoteAccountDao {
    @Query("SELECT * FROM remote_accounts ORDER BY createdAt DESC")
    fun observeAll(): Flow<List<RemoteAccountEntity>>

    @Query("SELECT * FROM remote_accounts")
    suspend fun getAll(): List<RemoteAccountEntity>

    @Query("SELECT * FROM remote_accounts WHERE id = :id")
    suspend fun getById(id: String): RemoteAccountEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(account: RemoteAccountEntity)

    @Query("DELETE FROM remote_accounts WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface SyncPairDao {
    @Query("SELECT * FROM sync_pairs ORDER BY name ASC")
    fun observeAll(): Flow<List<SyncPairEntity>>

    @Query("SELECT * FROM sync_pairs WHERE enabled = 1")
    suspend fun getEnabled(): List<SyncPairEntity>

    @Query("SELECT * FROM sync_pairs WHERE id = :id")
    suspend fun getById(id: String): SyncPairEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(pair: SyncPairEntity)

    @Query("DELETE FROM sync_pairs WHERE id = :id")
    suspend fun deleteById(id: String)
}

@Dao
interface SyncBaselineDao {
    @Query("SELECT * FROM sync_baselines WHERE syncPairId = :pairId")
    suspend fun getForPair(pairId: String): List<SyncBaselineEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<SyncBaselineEntity>)

    @Query("DELETE FROM sync_baselines WHERE syncPairId = :pairId")
    suspend fun deleteForPair(pairId: String)

    @Query("DELETE FROM sync_baselines WHERE key = :key")
    suspend fun deleteByKey(key: String)
}

@Dao
interface SyncLogDao {
    @Query("SELECT * FROM sync_logs ORDER BY timestamp DESC LIMIT 500")
    fun observeRecent(): Flow<List<SyncLogEntity>>

    @Query("SELECT * FROM sync_logs WHERE syncPairId = :pairId ORDER BY timestamp DESC LIMIT 200")
    fun observeForPair(pairId: String): Flow<List<SyncLogEntity>>

    @Insert
    suspend fun insert(log: SyncLogEntity)

    @Query("DELETE FROM sync_logs")
    suspend fun clearAll()
}

@Dao
interface BookmarkDao {
    @Query("SELECT * FROM bookmarks ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<BookmarkEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(bookmark: BookmarkEntity)

    @Query("DELETE FROM bookmarks WHERE path = :path")
    suspend fun deleteByPath(path: String)
}

@Dao
interface RecycleBinDao {
    @Query("SELECT * FROM recycle_bin ORDER BY deletedAt DESC")
    fun observeAll(): Flow<List<RecycleBinEntity>>

    @Query("SELECT * FROM recycle_bin")
    suspend fun getAll(): List<RecycleBinEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: RecycleBinEntity)

    @Query("DELETE FROM recycle_bin WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM recycle_bin")
    suspend fun clearAll()
}

@Dao
interface LockedFolderDao {
    @Query("SELECT * FROM locked_folders")
    fun observeAll(): Flow<List<LockedFolderEntity>>

    @Query("SELECT * FROM locked_folders WHERE path = :path")
    suspend fun getByPath(path: String): LockedFolderEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(folder: LockedFolderEntity)

    @Query("DELETE FROM locked_folders WHERE path = :path")
    suspend fun deleteByPath(path: String)
}
