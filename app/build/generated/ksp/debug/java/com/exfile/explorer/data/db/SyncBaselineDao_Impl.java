package com.exfile.explorer.data.db;

import android.database.Cursor;
import android.os.CancellationSignal;
import androidx.annotation.NonNull;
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

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class SyncBaselineDao_Impl implements SyncBaselineDao {
  private final RoomDatabase __db;

  private final EntityInsertionAdapter<SyncBaselineEntity> __insertionAdapterOfSyncBaselineEntity;

  private final SharedSQLiteStatement __preparedStmtOfDeleteForPair;

  private final SharedSQLiteStatement __preparedStmtOfDeleteByKey;

  public SyncBaselineDao_Impl(@NonNull final RoomDatabase __db) {
    this.__db = __db;
    this.__insertionAdapterOfSyncBaselineEntity = new EntityInsertionAdapter<SyncBaselineEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR REPLACE INTO `sync_baselines` (`key`,`syncPairId`,`relativePath`,`localSize`,`localModified`,`remoteSize`,`remoteModified`,`isDirectory`) VALUES (?,?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final SyncBaselineEntity entity) {
        statement.bindString(1, entity.getKey());
        statement.bindString(2, entity.getSyncPairId());
        statement.bindString(3, entity.getRelativePath());
        statement.bindLong(4, entity.getLocalSize());
        statement.bindLong(5, entity.getLocalModified());
        statement.bindLong(6, entity.getRemoteSize());
        statement.bindLong(7, entity.getRemoteModified());
        final int _tmp = entity.isDirectory() ? 1 : 0;
        statement.bindLong(8, _tmp);
      }
    };
    this.__preparedStmtOfDeleteForPair = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM sync_baselines WHERE syncPairId = ?";
        return _query;
      }
    };
    this.__preparedStmtOfDeleteByKey = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM sync_baselines WHERE key = ?";
        return _query;
      }
    };
  }

  @Override
  public Object upsertAll(final List<SyncBaselineEntity> items,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfSyncBaselineEntity.insert(items);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object deleteForPair(final String pairId, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfDeleteForPair.acquire();
        int _argIndex = 1;
        _stmt.bindString(_argIndex, pairId);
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
          __preparedStmtOfDeleteForPair.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object deleteByKey(final String key, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfDeleteByKey.acquire();
        int _argIndex = 1;
        _stmt.bindString(_argIndex, key);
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
          __preparedStmtOfDeleteByKey.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Object getForPair(final String pairId,
      final Continuation<? super List<SyncBaselineEntity>> $completion) {
    final String _sql = "SELECT * FROM sync_baselines WHERE syncPairId = ?";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, pairId);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<List<SyncBaselineEntity>>() {
      @Override
      @NonNull
      public List<SyncBaselineEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfKey = CursorUtil.getColumnIndexOrThrow(_cursor, "key");
          final int _cursorIndexOfSyncPairId = CursorUtil.getColumnIndexOrThrow(_cursor, "syncPairId");
          final int _cursorIndexOfRelativePath = CursorUtil.getColumnIndexOrThrow(_cursor, "relativePath");
          final int _cursorIndexOfLocalSize = CursorUtil.getColumnIndexOrThrow(_cursor, "localSize");
          final int _cursorIndexOfLocalModified = CursorUtil.getColumnIndexOrThrow(_cursor, "localModified");
          final int _cursorIndexOfRemoteSize = CursorUtil.getColumnIndexOrThrow(_cursor, "remoteSize");
          final int _cursorIndexOfRemoteModified = CursorUtil.getColumnIndexOrThrow(_cursor, "remoteModified");
          final int _cursorIndexOfIsDirectory = CursorUtil.getColumnIndexOrThrow(_cursor, "isDirectory");
          final List<SyncBaselineEntity> _result = new ArrayList<SyncBaselineEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final SyncBaselineEntity _item;
            final String _tmpKey;
            _tmpKey = _cursor.getString(_cursorIndexOfKey);
            final String _tmpSyncPairId;
            _tmpSyncPairId = _cursor.getString(_cursorIndexOfSyncPairId);
            final String _tmpRelativePath;
            _tmpRelativePath = _cursor.getString(_cursorIndexOfRelativePath);
            final long _tmpLocalSize;
            _tmpLocalSize = _cursor.getLong(_cursorIndexOfLocalSize);
            final long _tmpLocalModified;
            _tmpLocalModified = _cursor.getLong(_cursorIndexOfLocalModified);
            final long _tmpRemoteSize;
            _tmpRemoteSize = _cursor.getLong(_cursorIndexOfRemoteSize);
            final long _tmpRemoteModified;
            _tmpRemoteModified = _cursor.getLong(_cursorIndexOfRemoteModified);
            final boolean _tmpIsDirectory;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfIsDirectory);
            _tmpIsDirectory = _tmp != 0;
            _item = new SyncBaselineEntity(_tmpKey,_tmpSyncPairId,_tmpRelativePath,_tmpLocalSize,_tmpLocalModified,_tmpRemoteSize,_tmpRemoteModified,_tmpIsDirectory);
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

  @NonNull
  public static List<Class<?>> getRequiredConverters() {
    return Collections.emptyList();
  }
}
