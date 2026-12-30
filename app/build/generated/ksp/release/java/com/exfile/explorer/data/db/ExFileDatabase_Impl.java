package com.exfile.explorer.data.db;

import androidx.annotation.NonNull;
import androidx.room.DatabaseConfiguration;
import androidx.room.InvalidationTracker;
import androidx.room.RoomDatabase;
import androidx.room.RoomOpenHelper;
import androidx.room.migration.AutoMigrationSpec;
import androidx.room.migration.Migration;
import androidx.room.util.DBUtil;
import androidx.room.util.TableInfo;
import androidx.sqlite.db.SupportSQLiteDatabase;
import androidx.sqlite.db.SupportSQLiteOpenHelper;
import java.lang.Class;
import java.lang.Override;
import java.lang.String;
import java.lang.SuppressWarnings;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import javax.annotation.processing.Generated;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class ExFileDatabase_Impl extends ExFileDatabase {
  private volatile RemoteAccountDao _remoteAccountDao;

  private volatile SyncPairDao _syncPairDao;

  private volatile SyncBaselineDao _syncBaselineDao;

  private volatile SyncLogDao _syncLogDao;

  private volatile BookmarkDao _bookmarkDao;

  private volatile RecycleBinDao _recycleBinDao;

  private volatile LockedFolderDao _lockedFolderDao;

  @Override
  @NonNull
  protected SupportSQLiteOpenHelper createOpenHelper(@NonNull final DatabaseConfiguration config) {
    final SupportSQLiteOpenHelper.Callback _openCallback = new RoomOpenHelper(config, new RoomOpenHelper.Delegate(2) {
      @Override
      public void createAllTables(@NonNull final SupportSQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `remote_accounts` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `type` TEXT NOT NULL, `host` TEXT NOT NULL, `port` INTEGER NOT NULL, `username` TEXT NOT NULL, `passwordOrToken` TEXT NOT NULL, `refreshToken` TEXT NOT NULL, `shareOrBasePath` TEXT NOT NULL, `useHttps` INTEGER NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`id`))");
        db.execSQL("CREATE TABLE IF NOT EXISTS `sync_pairs` (`id` TEXT NOT NULL, `name` TEXT NOT NULL, `localPath` TEXT NOT NULL, `remoteAccountId` TEXT NOT NULL, `remotePath` TEXT NOT NULL, `direction` TEXT NOT NULL, `conflictPolicy` TEXT NOT NULL, `intervalMinutes` INTEGER NOT NULL, `wifiOnly` INTEGER NOT NULL, `realTimeWatch` INTEGER NOT NULL, `excludePatterns` TEXT NOT NULL, `enabled` INTEGER NOT NULL, `lastSyncTime` INTEGER NOT NULL, `lastSyncStatus` TEXT NOT NULL, `lastSyncSummary` TEXT NOT NULL, PRIMARY KEY(`id`))");
        db.execSQL("CREATE TABLE IF NOT EXISTS `sync_baselines` (`key` TEXT NOT NULL, `syncPairId` TEXT NOT NULL, `relativePath` TEXT NOT NULL, `localSize` INTEGER NOT NULL, `localModified` INTEGER NOT NULL, `remoteSize` INTEGER NOT NULL, `remoteModified` INTEGER NOT NULL, `isDirectory` INTEGER NOT NULL, PRIMARY KEY(`key`))");
        db.execSQL("CREATE TABLE IF NOT EXISTS `sync_logs` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `syncPairId` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `action` TEXT NOT NULL, `filePath` TEXT NOT NULL, `details` TEXT NOT NULL, `isError` INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS `bookmarks` (`path` TEXT NOT NULL, `name` TEXT NOT NULL, `providerId` TEXT NOT NULL, `addedAt` INTEGER NOT NULL, PRIMARY KEY(`path`))");
        db.execSQL("CREATE TABLE IF NOT EXISTS `recycle_bin` (`id` TEXT NOT NULL, `originalPath` TEXT NOT NULL, `trashPath` TEXT NOT NULL, `name` TEXT NOT NULL, `size` INTEGER NOT NULL, `isDirectory` INTEGER NOT NULL, `deletedAt` INTEGER NOT NULL, PRIMARY KEY(`id`))");
        db.execSQL("CREATE TABLE IF NOT EXISTS `locked_folders` (`path` TEXT NOT NULL, `pinHash` TEXT NOT NULL, `createdAt` INTEGER NOT NULL, PRIMARY KEY(`path`))");
        db.execSQL("CREATE TABLE IF NOT EXISTS room_master_table (id INTEGER PRIMARY KEY,identity_hash TEXT)");
        db.execSQL("INSERT OR REPLACE INTO room_master_table (id,identity_hash) VALUES(42, '4a00e5a4b4d2601acb139e8683b179c6')");
      }

      @Override
      public void dropAllTables(@NonNull final SupportSQLiteDatabase db) {
        db.execSQL("DROP TABLE IF EXISTS `remote_accounts`");
        db.execSQL("DROP TABLE IF EXISTS `sync_pairs`");
        db.execSQL("DROP TABLE IF EXISTS `sync_baselines`");
        db.execSQL("DROP TABLE IF EXISTS `sync_logs`");
        db.execSQL("DROP TABLE IF EXISTS `bookmarks`");
        db.execSQL("DROP TABLE IF EXISTS `recycle_bin`");
        db.execSQL("DROP TABLE IF EXISTS `locked_folders`");
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onDestructiveMigration(db);
          }
        }
      }

      @Override
      public void onCreate(@NonNull final SupportSQLiteDatabase db) {
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onCreate(db);
          }
        }
      }

      @Override
      public void onOpen(@NonNull final SupportSQLiteDatabase db) {
        mDatabase = db;
        internalInitInvalidationTracker(db);
        final List<? extends RoomDatabase.Callback> _callbacks = mCallbacks;
        if (_callbacks != null) {
          for (RoomDatabase.Callback _callback : _callbacks) {
            _callback.onOpen(db);
          }
        }
      }

      @Override
      public void onPreMigrate(@NonNull final SupportSQLiteDatabase db) {
        DBUtil.dropFtsSyncTriggers(db);
      }

      @Override
      public void onPostMigrate(@NonNull final SupportSQLiteDatabase db) {
      }

      @Override
      @NonNull
      public RoomOpenHelper.ValidationResult onValidateSchema(
          @NonNull final SupportSQLiteDatabase db) {
        final HashMap<String, TableInfo.Column> _columnsRemoteAccounts = new HashMap<String, TableInfo.Column>(11);
        _columnsRemoteAccounts.put("id", new TableInfo.Column("id", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsRemoteAccounts.put("name", new TableInfo.Column("name", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsRemoteAccounts.put("type", new TableInfo.Column("type", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsRemoteAccounts.put("host", new TableInfo.Column("host", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsRemoteAccounts.put("port", new TableInfo.Column("port", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsRemoteAccounts.put("username", new TableInfo.Column("username", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsRemoteAccounts.put("passwordOrToken", new TableInfo.Column("passwordOrToken", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsRemoteAccounts.put("refreshToken", new TableInfo.Column("refreshToken", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsRemoteAccounts.put("shareOrBasePath", new TableInfo.Column("shareOrBasePath", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsRemoteAccounts.put("useHttps", new TableInfo.Column("useHttps", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsRemoteAccounts.put("createdAt", new TableInfo.Column("createdAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysRemoteAccounts = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesRemoteAccounts = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoRemoteAccounts = new TableInfo("remote_accounts", _columnsRemoteAccounts, _foreignKeysRemoteAccounts, _indicesRemoteAccounts);
        final TableInfo _existingRemoteAccounts = TableInfo.read(db, "remote_accounts");
        if (!_infoRemoteAccounts.equals(_existingRemoteAccounts)) {
          return new RoomOpenHelper.ValidationResult(false, "remote_accounts(com.exfile.explorer.data.db.RemoteAccountEntity).\n"
                  + " Expected:\n" + _infoRemoteAccounts + "\n"
                  + " Found:\n" + _existingRemoteAccounts);
        }
        final HashMap<String, TableInfo.Column> _columnsSyncPairs = new HashMap<String, TableInfo.Column>(15);
        _columnsSyncPairs.put("id", new TableInfo.Column("id", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSyncPairs.put("name", new TableInfo.Column("name", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSyncPairs.put("localPath", new TableInfo.Column("localPath", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSyncPairs.put("remoteAccountId", new TableInfo.Column("remoteAccountId", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSyncPairs.put("remotePath", new TableInfo.Column("remotePath", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSyncPairs.put("direction", new TableInfo.Column("direction", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSyncPairs.put("conflictPolicy", new TableInfo.Column("conflictPolicy", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSyncPairs.put("intervalMinutes", new TableInfo.Column("intervalMinutes", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSyncPairs.put("wifiOnly", new TableInfo.Column("wifiOnly", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSyncPairs.put("realTimeWatch", new TableInfo.Column("realTimeWatch", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSyncPairs.put("excludePatterns", new TableInfo.Column("excludePatterns", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSyncPairs.put("enabled", new TableInfo.Column("enabled", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSyncPairs.put("lastSyncTime", new TableInfo.Column("lastSyncTime", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSyncPairs.put("lastSyncStatus", new TableInfo.Column("lastSyncStatus", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSyncPairs.put("lastSyncSummary", new TableInfo.Column("lastSyncSummary", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysSyncPairs = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesSyncPairs = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoSyncPairs = new TableInfo("sync_pairs", _columnsSyncPairs, _foreignKeysSyncPairs, _indicesSyncPairs);
        final TableInfo _existingSyncPairs = TableInfo.read(db, "sync_pairs");
        if (!_infoSyncPairs.equals(_existingSyncPairs)) {
          return new RoomOpenHelper.ValidationResult(false, "sync_pairs(com.exfile.explorer.data.db.SyncPairEntity).\n"
                  + " Expected:\n" + _infoSyncPairs + "\n"
                  + " Found:\n" + _existingSyncPairs);
        }
        final HashMap<String, TableInfo.Column> _columnsSyncBaselines = new HashMap<String, TableInfo.Column>(8);
        _columnsSyncBaselines.put("key", new TableInfo.Column("key", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSyncBaselines.put("syncPairId", new TableInfo.Column("syncPairId", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSyncBaselines.put("relativePath", new TableInfo.Column("relativePath", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSyncBaselines.put("localSize", new TableInfo.Column("localSize", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSyncBaselines.put("localModified", new TableInfo.Column("localModified", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSyncBaselines.put("remoteSize", new TableInfo.Column("remoteSize", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSyncBaselines.put("remoteModified", new TableInfo.Column("remoteModified", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSyncBaselines.put("isDirectory", new TableInfo.Column("isDirectory", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysSyncBaselines = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesSyncBaselines = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoSyncBaselines = new TableInfo("sync_baselines", _columnsSyncBaselines, _foreignKeysSyncBaselines, _indicesSyncBaselines);
        final TableInfo _existingSyncBaselines = TableInfo.read(db, "sync_baselines");
        if (!_infoSyncBaselines.equals(_existingSyncBaselines)) {
          return new RoomOpenHelper.ValidationResult(false, "sync_baselines(com.exfile.explorer.data.db.SyncBaselineEntity).\n"
                  + " Expected:\n" + _infoSyncBaselines + "\n"
                  + " Found:\n" + _existingSyncBaselines);
        }
        final HashMap<String, TableInfo.Column> _columnsSyncLogs = new HashMap<String, TableInfo.Column>(7);
        _columnsSyncLogs.put("id", new TableInfo.Column("id", "INTEGER", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSyncLogs.put("syncPairId", new TableInfo.Column("syncPairId", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSyncLogs.put("timestamp", new TableInfo.Column("timestamp", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSyncLogs.put("action", new TableInfo.Column("action", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSyncLogs.put("filePath", new TableInfo.Column("filePath", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSyncLogs.put("details", new TableInfo.Column("details", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsSyncLogs.put("isError", new TableInfo.Column("isError", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysSyncLogs = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesSyncLogs = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoSyncLogs = new TableInfo("sync_logs", _columnsSyncLogs, _foreignKeysSyncLogs, _indicesSyncLogs);
        final TableInfo _existingSyncLogs = TableInfo.read(db, "sync_logs");
        if (!_infoSyncLogs.equals(_existingSyncLogs)) {
          return new RoomOpenHelper.ValidationResult(false, "sync_logs(com.exfile.explorer.data.db.SyncLogEntity).\n"
                  + " Expected:\n" + _infoSyncLogs + "\n"
                  + " Found:\n" + _existingSyncLogs);
        }
        final HashMap<String, TableInfo.Column> _columnsBookmarks = new HashMap<String, TableInfo.Column>(4);
        _columnsBookmarks.put("path", new TableInfo.Column("path", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsBookmarks.put("name", new TableInfo.Column("name", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsBookmarks.put("providerId", new TableInfo.Column("providerId", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsBookmarks.put("addedAt", new TableInfo.Column("addedAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysBookmarks = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesBookmarks = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoBookmarks = new TableInfo("bookmarks", _columnsBookmarks, _foreignKeysBookmarks, _indicesBookmarks);
        final TableInfo _existingBookmarks = TableInfo.read(db, "bookmarks");
        if (!_infoBookmarks.equals(_existingBookmarks)) {
          return new RoomOpenHelper.ValidationResult(false, "bookmarks(com.exfile.explorer.data.db.BookmarkEntity).\n"
                  + " Expected:\n" + _infoBookmarks + "\n"
                  + " Found:\n" + _existingBookmarks);
        }
        final HashMap<String, TableInfo.Column> _columnsRecycleBin = new HashMap<String, TableInfo.Column>(7);
        _columnsRecycleBin.put("id", new TableInfo.Column("id", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsRecycleBin.put("originalPath", new TableInfo.Column("originalPath", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsRecycleBin.put("trashPath", new TableInfo.Column("trashPath", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsRecycleBin.put("name", new TableInfo.Column("name", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsRecycleBin.put("size", new TableInfo.Column("size", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsRecycleBin.put("isDirectory", new TableInfo.Column("isDirectory", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsRecycleBin.put("deletedAt", new TableInfo.Column("deletedAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysRecycleBin = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesRecycleBin = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoRecycleBin = new TableInfo("recycle_bin", _columnsRecycleBin, _foreignKeysRecycleBin, _indicesRecycleBin);
        final TableInfo _existingRecycleBin = TableInfo.read(db, "recycle_bin");
        if (!_infoRecycleBin.equals(_existingRecycleBin)) {
          return new RoomOpenHelper.ValidationResult(false, "recycle_bin(com.exfile.explorer.data.db.RecycleBinEntity).\n"
                  + " Expected:\n" + _infoRecycleBin + "\n"
                  + " Found:\n" + _existingRecycleBin);
        }
        final HashMap<String, TableInfo.Column> _columnsLockedFolders = new HashMap<String, TableInfo.Column>(3);
        _columnsLockedFolders.put("path", new TableInfo.Column("path", "TEXT", true, 1, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsLockedFolders.put("pinHash", new TableInfo.Column("pinHash", "TEXT", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        _columnsLockedFolders.put("createdAt", new TableInfo.Column("createdAt", "INTEGER", true, 0, null, TableInfo.CREATED_FROM_ENTITY));
        final HashSet<TableInfo.ForeignKey> _foreignKeysLockedFolders = new HashSet<TableInfo.ForeignKey>(0);
        final HashSet<TableInfo.Index> _indicesLockedFolders = new HashSet<TableInfo.Index>(0);
        final TableInfo _infoLockedFolders = new TableInfo("locked_folders", _columnsLockedFolders, _foreignKeysLockedFolders, _indicesLockedFolders);
        final TableInfo _existingLockedFolders = TableInfo.read(db, "locked_folders");
        if (!_infoLockedFolders.equals(_existingLockedFolders)) {
          return new RoomOpenHelper.ValidationResult(false, "locked_folders(com.exfile.explorer.data.db.LockedFolderEntity).\n"
                  + " Expected:\n" + _infoLockedFolders + "\n"
                  + " Found:\n" + _existingLockedFolders);
        }
        return new RoomOpenHelper.ValidationResult(true, null);
      }
    }, "4a00e5a4b4d2601acb139e8683b179c6", "f794f161d48a418f01b7824d89a4d8e1");
    final SupportSQLiteOpenHelper.Configuration _sqliteConfig = SupportSQLiteOpenHelper.Configuration.builder(config.context).name(config.name).callback(_openCallback).build();
    final SupportSQLiteOpenHelper _helper = config.sqliteOpenHelperFactory.create(_sqliteConfig);
    return _helper;
  }

  @Override
  @NonNull
  protected InvalidationTracker createInvalidationTracker() {
    final HashMap<String, String> _shadowTablesMap = new HashMap<String, String>(0);
    final HashMap<String, Set<String>> _viewTables = new HashMap<String, Set<String>>(0);
    return new InvalidationTracker(this, _shadowTablesMap, _viewTables, "remote_accounts","sync_pairs","sync_baselines","sync_logs","bookmarks","recycle_bin","locked_folders");
  }

  @Override
  public void clearAllTables() {
    super.assertNotMainThread();
    final SupportSQLiteDatabase _db = super.getOpenHelper().getWritableDatabase();
    try {
      super.beginTransaction();
      _db.execSQL("DELETE FROM `remote_accounts`");
      _db.execSQL("DELETE FROM `sync_pairs`");
      _db.execSQL("DELETE FROM `sync_baselines`");
      _db.execSQL("DELETE FROM `sync_logs`");
      _db.execSQL("DELETE FROM `bookmarks`");
      _db.execSQL("DELETE FROM `recycle_bin`");
      _db.execSQL("DELETE FROM `locked_folders`");
      super.setTransactionSuccessful();
    } finally {
      super.endTransaction();
      _db.query("PRAGMA wal_checkpoint(FULL)").close();
      if (!_db.inTransaction()) {
        _db.execSQL("VACUUM");
      }
    }
  }

  @Override
  @NonNull
  protected Map<Class<?>, List<Class<?>>> getRequiredTypeConverters() {
    final HashMap<Class<?>, List<Class<?>>> _typeConvertersMap = new HashMap<Class<?>, List<Class<?>>>();
    _typeConvertersMap.put(RemoteAccountDao.class, RemoteAccountDao_Impl.getRequiredConverters());
    _typeConvertersMap.put(SyncPairDao.class, SyncPairDao_Impl.getRequiredConverters());
    _typeConvertersMap.put(SyncBaselineDao.class, SyncBaselineDao_Impl.getRequiredConverters());
    _typeConvertersMap.put(SyncLogDao.class, SyncLogDao_Impl.getRequiredConverters());
    _typeConvertersMap.put(BookmarkDao.class, BookmarkDao_Impl.getRequiredConverters());
    _typeConvertersMap.put(RecycleBinDao.class, RecycleBinDao_Impl.getRequiredConverters());
    _typeConvertersMap.put(LockedFolderDao.class, LockedFolderDao_Impl.getRequiredConverters());
    return _typeConvertersMap;
  }

  @Override
  @NonNull
  public Set<Class<? extends AutoMigrationSpec>> getRequiredAutoMigrationSpecs() {
    final HashSet<Class<? extends AutoMigrationSpec>> _autoMigrationSpecsSet = new HashSet<Class<? extends AutoMigrationSpec>>();
    return _autoMigrationSpecsSet;
  }

  @Override
  @NonNull
  public List<Migration> getAutoMigrations(
      @NonNull final Map<Class<? extends AutoMigrationSpec>, AutoMigrationSpec> autoMigrationSpecs) {
    final List<Migration> _autoMigrations = new ArrayList<Migration>();
    return _autoMigrations;
  }

  @Override
  public RemoteAccountDao remoteAccountDao() {
    if (_remoteAccountDao != null) {
      return _remoteAccountDao;
    } else {
      synchronized(this) {
        if(_remoteAccountDao == null) {
          _remoteAccountDao = new RemoteAccountDao_Impl(this);
        }
        return _remoteAccountDao;
      }
    }
  }

  @Override
  public SyncPairDao syncPairDao() {
    if (_syncPairDao != null) {
      return _syncPairDao;
    } else {
      synchronized(this) {
        if(_syncPairDao == null) {
          _syncPairDao = new SyncPairDao_Impl(this);
        }
        return _syncPairDao;
      }
    }
  }

  @Override
  public SyncBaselineDao syncBaselineDao() {
    if (_syncBaselineDao != null) {
      return _syncBaselineDao;
    } else {
      synchronized(this) {
        if(_syncBaselineDao == null) {
          _syncBaselineDao = new SyncBaselineDao_Impl(this);
        }
        return _syncBaselineDao;
      }
    }
  }

  @Override
  public SyncLogDao syncLogDao() {
    if (_syncLogDao != null) {
      return _syncLogDao;
    } else {
      synchronized(this) {
        if(_syncLogDao == null) {
          _syncLogDao = new SyncLogDao_Impl(this);
        }
        return _syncLogDao;
      }
    }
  }

  @Override
  public BookmarkDao bookmarkDao() {
    if (_bookmarkDao != null) {
      return _bookmarkDao;
    } else {
      synchronized(this) {
        if(_bookmarkDao == null) {
          _bookmarkDao = new BookmarkDao_Impl(this);
        }
        return _bookmarkDao;
      }
    }
  }

  @Override
  public RecycleBinDao recycleBinDao() {
    if (_recycleBinDao != null) {
      return _recycleBinDao;
    } else {
      synchronized(this) {
        if(_recycleBinDao == null) {
          _recycleBinDao = new RecycleBinDao_Impl(this);
        }
        return _recycleBinDao;
      }
    }
  }

  @Override
  public LockedFolderDao lockedFolderDao() {
    if (_lockedFolderDao != null) {
      return _lockedFolderDao;
    } else {
      synchronized(this) {
        if(_lockedFolderDao == null) {
          _lockedFolderDao = new LockedFolderDao_Impl(this);
        }
        return _lockedFolderDao;
      }
    }
  }
}
