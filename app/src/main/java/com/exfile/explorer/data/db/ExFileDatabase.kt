package com.exfile.explorer.data.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase

@Database(
    entities = [
        RemoteAccountEntity::class,
        SyncPairEntity::class,
        SyncBaselineEntity::class,
        SyncLogEntity::class,
        BookmarkEntity::class,
        RecycleBinEntity::class,
        LockedFolderEntity::class
    ],
    version = 2,
    exportSchema = false
)
abstract class ExFileDatabase : RoomDatabase() {
    abstract fun remoteAccountDao(): RemoteAccountDao
    abstract fun syncPairDao(): SyncPairDao
    abstract fun syncBaselineDao(): SyncBaselineDao
    abstract fun syncLogDao(): SyncLogDao
    abstract fun bookmarkDao(): BookmarkDao
    abstract fun recycleBinDao(): RecycleBinDao
    abstract fun lockedFolderDao(): LockedFolderDao

    companion object {
        @Volatile
        private var INSTANCE: ExFileDatabase? = null

        private val MIGRATION_1_2 = object : Migration(1, 2) {
            override fun migrate(db: SupportSQLiteDatabase) {
                db.execSQL(
                    "CREATE TABLE IF NOT EXISTS `locked_folders` (`path` TEXT NOT NULL, `pinHash` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`path`))"
                )
            }
        }

        fun getInstance(context: Context): ExFileDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    ExFileDatabase::class.java,
                    "exfile_database.db"
                ).addMigrations(MIGRATION_1_2).build().also { INSTANCE = it }
            }
        }
    }
}
