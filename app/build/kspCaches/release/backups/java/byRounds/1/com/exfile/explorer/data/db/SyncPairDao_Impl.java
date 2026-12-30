package com.exfile.explorer.data.db;

import android.database.Cursor;
import android.os.CancellationSignal;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.room.CoroutinesRoom;
import androidx.room.EntityInsertionAdapter;
import androidx.room.RoomDatabase;
import androidx.room.RoomSQLiteQuery;
import androidx.room.SharedSQLiteStatement;
import androidx.room.util.CursorUtil;
import androidx.room.util.DBUtil;
import androidx.sqlite.db.SupportSQLiteStatement;
import java.lang.Class;
import java.lang.Exception;
import java.lang.Object;
import java.lang.Override;
import java.lang.String;
import java.lang.SuppressWarnings;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.concurrent.Callable;
import javax.annotation.processing.Generated;
import kotlin.Unit;
import kotlin.coroutines.Continuation;
import kotlinx.coroutines.flow.Flow;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class SyncPairDao_Impl implements SyncPairDao {
  private final RoomDatabase __db;

  private final EntityInsertionAdapter<SyncPairEntity> __insertionAdapterOfSyncPairEntity;

  private final SharedSQLiteStatement __preparedStmtOfDeleteById;

  public SyncPairDao_Impl(@NonNull final RoomDatabase __db) {
    this.__db = __db;
    this.__insertionAdapterOfSyncPairEntity = new EntityInsertionAdapter<SyncPairEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR REPLACE INTO `sync_pairs` (`id`,`name`,`localPath`,`remoteAccountId`,`remotePath`,`direction`,`conflictPolicy`,`intervalMinutes`,`wifiOnly`,`realTimeWatch`,`excludePatterns`,`enabled`,`lastSyncTime`,`lastSyncStatus`,`lastSyncSummary`) VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final SyncPairEntity entity) {
        statement.bindString(1, entity.getId());
        statement.bindString(2, entity.getName());
        statement.bindString(3, entity.getLocalPath());
        statement.bindString(4, entity.getRemoteAccountId());
        statement.bindString(5, entity.getRemotePath());
        statement.bindString(6, entity.getDirection());
        statement.bindString(7, entity.getConflictPolicy());
        statement.bindLong(8, entity.getIntervalMinutes());
        final int _tmp = entity.getWifiOnly() ? 1 : 0;
        statement.bindLong(9, _tmp);
        final int _tmp_1 = entity.getRealTimeWatch() ? 1 : 0;
        statement.bindLong(10, _tmp_1);
        statement.bindString(11, entity.getExcludePatterns());
        final int _tmp_2 = entity.getEnabled() ? 1 : 0;
        statement.bindLong(12, _tmp_2);
        statement.bindLong(13, entity.getLastSyncTime());
        statement.bindString(14, entity.getLastSyncStatus());
        statement.bindString(15, entity.getLastSyncSummary());
      }
    };
    this.__preparedStmtOfDeleteById = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM sync_pairs WHERE id = ?";
        return _query;
      }
    };
  }

  @Override
  public Object upsert(final SyncPairEntity pair, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfSyncPairEntity.insert(pair);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object deleteById(final String id, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfDeleteById.acquire();
        int _argIndex = 1;
        _stmt.bindString(_argIndex, id);
        try {
          __db.beginTransaction();
          try {
            _stmt.executeUpdateDelete();
            __db.setTransactionSuccessful();
            return Unit.INSTANCE;
          } finally {
            __db.endTransaction();
          }
        } finally {
          __preparedStmtOfDeleteById.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Flow<List<SyncPairEntity>> observeAll() {
    final String _sql = "SELECT * FROM sync_pairs ORDER BY name ASC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"sync_pairs"}, new Callable<List<SyncPairEntity>>() {
      @Override
      @NonNull
      public List<SyncPairEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfName = CursorUtil.getColumnIndexOrThrow(_cursor, "name");
          final int _cursorIndexOfLocalPath = CursorUtil.getColumnIndexOrThrow(_cursor, "localPath");
          final int _cursorIndexOfRemoteAccountId = CursorUtil.getColumnIndexOrThrow(_cursor, "remoteAccountId");
          final int _cursorIndexOfRemotePath = CursorUtil.getColumnIndexOrThrow(_cursor, "remotePath");
          final int _cursorIndexOfDirection = CursorUtil.getColumnIndexOrThrow(_cursor, "direction");
          final int _cursorIndexOfConflictPolicy = CursorUtil.getColumnIndexOrThrow(_cursor, "conflictPolicy");
          final int _cursorIndexOfIntervalMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "intervalMinutes");
          final int _cursorIndexOfWifiOnly = CursorUtil.getColumnIndexOrThrow(_cursor, "wifiOnly");
          final int _cursorIndexOfRealTimeWatch = CursorUtil.getColumnIndexOrThrow(_cursor, "realTimeWatch");
          final int _cursorIndexOfExcludePatterns = CursorUtil.getColumnIndexOrThrow(_cursor, "excludePatterns");
          final int _cursorIndexOfEnabled = CursorUtil.getColumnIndexOrThrow(_cursor, "enabled");
          final int _cursorIndexOfLastSyncTime = CursorUtil.getColumnIndexOrThrow(_cursor, "lastSyncTime");
          final int _cursorIndexOfLastSyncStatus = CursorUtil.getColumnIndexOrThrow(_cursor, "lastSyncStatus");
          final int _cursorIndexOfLastSyncSummary = CursorUtil.getColumnIndexOrThrow(_cursor, "lastSyncSummary");
          final List<SyncPairEntity> _result = new ArrayList<SyncPairEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final SyncPairEntity _item;
            final String _tmpId;
            _tmpId = _cursor.getString(_cursorIndexOfId);
            final String _tmpName;
            _tmpName = _cursor.getString(_cursorIndexOfName);
            final String _tmpLocalPath;
            _tmpLocalPath = _cursor.getString(_cursorIndexOfLocalPath);
            final String _tmpRemoteAccountId;
            _tmpRemoteAccountId = _cursor.getString(_cursorIndexOfRemoteAccountId);
            final String _tmpRemotePath;
            _tmpRemotePath = _cursor.getString(_cursorIndexOfRemotePath);
            final String _tmpDirection;
            _tmpDirection = _cursor.getString(_cursorIndexOfDirection);
            final String _tmpConflictPolicy;
            _tmpConflictPolicy = _cursor.getString(_cursorIndexOfConflictPolicy);
            final int _tmpIntervalMinutes;
            _tmpIntervalMinutes = _cursor.getInt(_cursorIndexOfIntervalMinutes);
            final boolean _tmpWifiOnly;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfWifiOnly);
            _tmpWifiOnly = _tmp != 0;
            final boolean _tmpRealTimeWatch;
            final int _tmp_1;
            _tmp_1 = _cursor.getInt(_cursorIndexOfRealTimeWatch);
            _tmpRealTimeWatch = _tmp_1 != 0;
            final String _tmpExcludePatterns;
            _tmpExcludePatterns = _cursor.getString(_cursorIndexOfExcludePatterns);
            final boolean _tmpEnabled;
            final int _tmp_2;
            _tmp_2 = _cursor.getInt(_cursorIndexOfEnabled);
            _tmpEnabled = _tmp_2 != 0;
            final long _tmpLastSyncTime;
            _tmpLastSyncTime = _cursor.getLong(_cursorIndexOfLastSyncTime);
            final String _tmpLastSyncStatus;
            _tmpLastSyncStatus = _cursor.getString(_cursorIndexOfLastSyncStatus);
            final String _tmpLastSyncSummary;
            _tmpLastSyncSummary = _cursor.getString(_cursorIndexOfLastSyncSummary);
            _item = new SyncPairEntity(_tmpId,_tmpName,_tmpLocalPath,_tmpRemoteAccountId,_tmpRemotePath,_tmpDirection,_tmpConflictPolicy,_tmpIntervalMinutes,_tmpWifiOnly,_tmpRealTimeWatch,_tmpExcludePatterns,_tmpEnabled,_tmpLastSyncTime,_tmpLastSyncStatus,_tmpLastSyncSummary);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
        }
      }

      @Override
      protected void finalize() {
        _statement.release();
      }
    });
  }

  @Override
  public Object getEnabled(final Continuation<? super List<SyncPairEntity>> $completion) {
    final String _sql = "SELECT * FROM sync_pairs WHERE enabled = 1";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<List<SyncPairEntity>>() {
      @Override
      @NonNull
      public List<SyncPairEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfName = CursorUtil.getColumnIndexOrThrow(_cursor, "name");
          final int _cursorIndexOfLocalPath = CursorUtil.getColumnIndexOrThrow(_cursor, "localPath");
          final int _cursorIndexOfRemoteAccountId = CursorUtil.getColumnIndexOrThrow(_cursor, "remoteAccountId");
          final int _cursorIndexOfRemotePath = CursorUtil.getColumnIndexOrThrow(_cursor, "remotePath");
          final int _cursorIndexOfDirection = CursorUtil.getColumnIndexOrThrow(_cursor, "direction");
          final int _cursorIndexOfConflictPolicy = CursorUtil.getColumnIndexOrThrow(_cursor, "conflictPolicy");
          final int _cursorIndexOfIntervalMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "intervalMinutes");
          final int _cursorIndexOfWifiOnly = CursorUtil.getColumnIndexOrThrow(_cursor, "wifiOnly");
          final int _cursorIndexOfRealTimeWatch = CursorUtil.getColumnIndexOrThrow(_cursor, "realTimeWatch");
          final int _cursorIndexOfExcludePatterns = CursorUtil.getColumnIndexOrThrow(_cursor, "excludePatterns");
          final int _cursorIndexOfEnabled = CursorUtil.getColumnIndexOrThrow(_cursor, "enabled");
          final int _cursorIndexOfLastSyncTime = CursorUtil.getColumnIndexOrThrow(_cursor, "lastSyncTime");
          final int _cursorIndexOfLastSyncStatus = CursorUtil.getColumnIndexOrThrow(_cursor, "lastSyncStatus");
          final int _cursorIndexOfLastSyncSummary = CursorUtil.getColumnIndexOrThrow(_cursor, "lastSyncSummary");
          final List<SyncPairEntity> _result = new ArrayList<SyncPairEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final SyncPairEntity _item;
            final String _tmpId;
            _tmpId = _cursor.getString(_cursorIndexOfId);
            final String _tmpName;
            _tmpName = _cursor.getString(_cursorIndexOfName);
            final String _tmpLocalPath;
            _tmpLocalPath = _cursor.getString(_cursorIndexOfLocalPath);
            final String _tmpRemoteAccountId;
            _tmpRemoteAccountId = _cursor.getString(_cursorIndexOfRemoteAccountId);
            final String _tmpRemotePath;
            _tmpRemotePath = _cursor.getString(_cursorIndexOfRemotePath);
            final String _tmpDirection;
            _tmpDirection = _cursor.getString(_cursorIndexOfDirection);
            final String _tmpConflictPolicy;
            _tmpConflictPolicy = _cursor.getString(_cursorIndexOfConflictPolicy);
            final int _tmpIntervalMinutes;
            _tmpIntervalMinutes = _cursor.getInt(_cursorIndexOfIntervalMinutes);
            final boolean _tmpWifiOnly;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfWifiOnly);
            _tmpWifiOnly = _tmp != 0;
            final boolean _tmpRealTimeWatch;
            final int _tmp_1;
            _tmp_1 = _cursor.getInt(_cursorIndexOfRealTimeWatch);
            _tmpRealTimeWatch = _tmp_1 != 0;
            final String _tmpExcludePatterns;
            _tmpExcludePatterns = _cursor.getString(_cursorIndexOfExcludePatterns);
            final boolean _tmpEnabled;
            final int _tmp_2;
            _tmp_2 = _cursor.getInt(_cursorIndexOfEnabled);
            _tmpEnabled = _tmp_2 != 0;
            final long _tmpLastSyncTime;
            _tmpLastSyncTime = _cursor.getLong(_cursorIndexOfLastSyncTime);
            final String _tmpLastSyncStatus;
            _tmpLastSyncStatus = _cursor.getString(_cursorIndexOfLastSyncStatus);
            final String _tmpLastSyncSummary;
            _tmpLastSyncSummary = _cursor.getString(_cursorIndexOfLastSyncSummary);
            _item = new SyncPairEntity(_tmpId,_tmpName,_tmpLocalPath,_tmpRemoteAccountId,_tmpRemotePath,_tmpDirection,_tmpConflictPolicy,_tmpIntervalMinutes,_tmpWifiOnly,_tmpRealTimeWatch,_tmpExcludePatterns,_tmpEnabled,_tmpLastSyncTime,_tmpLastSyncStatus,_tmpLastSyncSummary);
            _result.add(_item);
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @Override
  public Object getById(final String id, final Continuation<? super SyncPairEntity> $completion) {
    final String _sql = "SELECT * FROM sync_pairs WHERE id = ?";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, id);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<SyncPairEntity>() {
      @Override
      @Nullable
      public SyncPairEntity call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfName = CursorUtil.getColumnIndexOrThrow(_cursor, "name");
          final int _cursorIndexOfLocalPath = CursorUtil.getColumnIndexOrThrow(_cursor, "localPath");
          final int _cursorIndexOfRemoteAccountId = CursorUtil.getColumnIndexOrThrow(_cursor, "remoteAccountId");
          final int _cursorIndexOfRemotePath = CursorUtil.getColumnIndexOrThrow(_cursor, "remotePath");
          final int _cursorIndexOfDirection = CursorUtil.getColumnIndexOrThrow(_cursor, "direction");
          final int _cursorIndexOfConflictPolicy = CursorUtil.getColumnIndexOrThrow(_cursor, "conflictPolicy");
          final int _cursorIndexOfIntervalMinutes = CursorUtil.getColumnIndexOrThrow(_cursor, "intervalMinutes");
          final int _cursorIndexOfWifiOnly = CursorUtil.getColumnIndexOrThrow(_cursor, "wifiOnly");
          final int _cursorIndexOfRealTimeWatch = CursorUtil.getColumnIndexOrThrow(_cursor, "realTimeWatch");
          final int _cursorIndexOfExcludePatterns = CursorUtil.getColumnIndexOrThrow(_cursor, "excludePatterns");
          final int _cursorIndexOfEnabled = CursorUtil.getColumnIndexOrThrow(_cursor, "enabled");
          final int _cursorIndexOfLastSyncTime = CursorUtil.getColumnIndexOrThrow(_cursor, "lastSyncTime");
          final int _cursorIndexOfLastSyncStatus = CursorUtil.getColumnIndexOrThrow(_cursor, "lastSyncStatus");
          final int _cursorIndexOfLastSyncSummary = CursorUtil.getColumnIndexOrThrow(_cursor, "lastSyncSummary");
          final SyncPairEntity _result;
          if (_cursor.moveToFirst()) {
            final String _tmpId;
            _tmpId = _cursor.getString(_cursorIndexOfId);
            final String _tmpName;
            _tmpName = _cursor.getString(_cursorIndexOfName);
            final String _tmpLocalPath;
            _tmpLocalPath = _cursor.getString(_cursorIndexOfLocalPath);
            final String _tmpRemoteAccountId;
            _tmpRemoteAccountId = _cursor.getString(_cursorIndexOfRemoteAccountId);
            final String _tmpRemotePath;
            _tmpRemotePath = _cursor.getString(_cursorIndexOfRemotePath);
            final String _tmpDirection;
            _tmpDirection = _cursor.getString(_cursorIndexOfDirection);
            final String _tmpConflictPolicy;
            _tmpConflictPolicy = _cursor.getString(_cursorIndexOfConflictPolicy);
            final int _tmpIntervalMinutes;
            _tmpIntervalMinutes = _cursor.getInt(_cursorIndexOfIntervalMinutes);
            final boolean _tmpWifiOnly;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfWifiOnly);
            _tmpWifiOnly = _tmp != 0;
            final boolean _tmpRealTimeWatch;
            final int _tmp_1;
            _tmp_1 = _cursor.getInt(_cursorIndexOfRealTimeWatch);
            _tmpRealTimeWatch = _tmp_1 != 0;
            final String _tmpExcludePatterns;
            _tmpExcludePatterns = _cursor.getString(_cursorIndexOfExcludePatterns);
            final boolean _tmpEnabled;
            final int _tmp_2;
            _tmp_2 = _cursor.getInt(_cursorIndexOfEnabled);
            _tmpEnabled = _tmp_2 != 0;
            final long _tmpLastSyncTime;
            _tmpLastSyncTime = _cursor.getLong(_cursorIndexOfLastSyncTime);
            final String _tmpLastSyncStatus;
            _tmpLastSyncStatus = _cursor.getString(_cursorIndexOfLastSyncStatus);
            final String _tmpLastSyncSummary;
            _tmpLastSyncSummary = _cursor.getString(_cursorIndexOfLastSyncSummary);
            _result = new SyncPairEntity(_tmpId,_tmpName,_tmpLocalPath,_tmpRemoteAccountId,_tmpRemotePath,_tmpDirection,_tmpConflictPolicy,_tmpIntervalMinutes,_tmpWifiOnly,_tmpRealTimeWatch,_tmpExcludePatterns,_tmpEnabled,_tmpLastSyncTime,_tmpLastSyncStatus,_tmpLastSyncSummary);
          } else {
            _result = null;
          }
          return _result;
        } finally {
          _cursor.close();
          _statement.release();
        }
      }
    }, $completion);
  }

  @NonNull
  public static List<Class<?>> getRequiredConverters() {
    return Collections.emptyList();
  }
}
