package com.exfile.explorer.data.db;

import android.database.Cursor;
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
import kotlinx.coroutines.flow.Flow;

@Generated("androidx.room.RoomProcessor")
@SuppressWarnings({"unchecked", "deprecation"})
public final class SyncLogDao_Impl implements SyncLogDao {
  private final RoomDatabase __db;

  private final EntityInsertionAdapter<SyncLogEntity> __insertionAdapterOfSyncLogEntity;

  private final SharedSQLiteStatement __preparedStmtOfClearAll;

  public SyncLogDao_Impl(@NonNull final RoomDatabase __db) {
    this.__db = __db;
    this.__insertionAdapterOfSyncLogEntity = new EntityInsertionAdapter<SyncLogEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR ABORT INTO `sync_logs` (`id`,`syncPairId`,`timestamp`,`action`,`filePath`,`details`,`isError`) VALUES (nullif(?, 0),?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final SyncLogEntity entity) {
        statement.bindLong(1, entity.getId());
        statement.bindString(2, entity.getSyncPairId());
        statement.bindLong(3, entity.getTimestamp());
        statement.bindString(4, entity.getAction());
        statement.bindString(5, entity.getFilePath());
        statement.bindString(6, entity.getDetails());
        final int _tmp = entity.isError() ? 1 : 0;
        statement.bindLong(7, _tmp);
      }
    };
    this.__preparedStmtOfClearAll = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM sync_logs";
        return _query;
      }
    };
  }

  @Override
  public Object insert(final SyncLogEntity log, final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfSyncLogEntity.insert(log);
          __db.setTransactionSuccessful();
          return Unit.INSTANCE;
        } finally {
          __db.endTransaction();
        }
      }
    }, $completion);
  }

  @Override
  public Object clearAll(final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        final SupportSQLiteStatement _stmt = __preparedStmtOfClearAll.acquire();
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
          __preparedStmtOfClearAll.release(_stmt);
        }
      }
    }, $completion);
  }

  @Override
  public Flow<List<SyncLogEntity>> observeRecent() {
    final String _sql = "SELECT * FROM sync_logs ORDER BY timestamp DESC LIMIT 500";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"sync_logs"}, new Callable<List<SyncLogEntity>>() {
      @Override
      @NonNull
      public List<SyncLogEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfSyncPairId = CursorUtil.getColumnIndexOrThrow(_cursor, "syncPairId");
          final int _cursorIndexOfTimestamp = CursorUtil.getColumnIndexOrThrow(_cursor, "timestamp");
          final int _cursorIndexOfAction = CursorUtil.getColumnIndexOrThrow(_cursor, "action");
          final int _cursorIndexOfFilePath = CursorUtil.getColumnIndexOrThrow(_cursor, "filePath");
          final int _cursorIndexOfDetails = CursorUtil.getColumnIndexOrThrow(_cursor, "details");
          final int _cursorIndexOfIsError = CursorUtil.getColumnIndexOrThrow(_cursor, "isError");
          final List<SyncLogEntity> _result = new ArrayList<SyncLogEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final SyncLogEntity _item;
            final long _tmpId;
            _tmpId = _cursor.getLong(_cursorIndexOfId);
            final String _tmpSyncPairId;
            _tmpSyncPairId = _cursor.getString(_cursorIndexOfSyncPairId);
            final long _tmpTimestamp;
            _tmpTimestamp = _cursor.getLong(_cursorIndexOfTimestamp);
            final String _tmpAction;
            _tmpAction = _cursor.getString(_cursorIndexOfAction);
            final String _tmpFilePath;
            _tmpFilePath = _cursor.getString(_cursorIndexOfFilePath);
            final String _tmpDetails;
            _tmpDetails = _cursor.getString(_cursorIndexOfDetails);
            final boolean _tmpIsError;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfIsError);
            _tmpIsError = _tmp != 0;
            _item = new SyncLogEntity(_tmpId,_tmpSyncPairId,_tmpTimestamp,_tmpAction,_tmpFilePath,_tmpDetails,_tmpIsError);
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
  public Flow<List<SyncLogEntity>> observeForPair(final String pairId) {
    final String _sql = "SELECT * FROM sync_logs WHERE syncPairId = ? ORDER BY timestamp DESC LIMIT 200";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, pairId);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"sync_logs"}, new Callable<List<SyncLogEntity>>() {
      @Override
      @NonNull
      public List<SyncLogEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfSyncPairId = CursorUtil.getColumnIndexOrThrow(_cursor, "syncPairId");
          final int _cursorIndexOfTimestamp = CursorUtil.getColumnIndexOrThrow(_cursor, "timestamp");
          final int _cursorIndexOfAction = CursorUtil.getColumnIndexOrThrow(_cursor, "action");
          final int _cursorIndexOfFilePath = CursorUtil.getColumnIndexOrThrow(_cursor, "filePath");
          final int _cursorIndexOfDetails = CursorUtil.getColumnIndexOrThrow(_cursor, "details");
          final int _cursorIndexOfIsError = CursorUtil.getColumnIndexOrThrow(_cursor, "isError");
          final List<SyncLogEntity> _result = new ArrayList<SyncLogEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final SyncLogEntity _item;
            final long _tmpId;
            _tmpId = _cursor.getLong(_cursorIndexOfId);
            final String _tmpSyncPairId;
            _tmpSyncPairId = _cursor.getString(_cursorIndexOfSyncPairId);
            final long _tmpTimestamp;
            _tmpTimestamp = _cursor.getLong(_cursorIndexOfTimestamp);
            final String _tmpAction;
            _tmpAction = _cursor.getString(_cursorIndexOfAction);
            final String _tmpFilePath;
            _tmpFilePath = _cursor.getString(_cursorIndexOfFilePath);
            final String _tmpDetails;
            _tmpDetails = _cursor.getString(_cursorIndexOfDetails);
            final boolean _tmpIsError;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfIsError);
            _tmpIsError = _tmp != 0;
            _item = new SyncLogEntity(_tmpId,_tmpSyncPairId,_tmpTimestamp,_tmpAction,_tmpFilePath,_tmpDetails,_tmpIsError);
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

  @NonNull
  public static List<Class<?>> getRequiredConverters() {
    return Collections.emptyList();
  }
}
