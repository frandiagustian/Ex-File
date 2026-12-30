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
public final class RemoteAccountDao_Impl implements RemoteAccountDao {
  private final RoomDatabase __db;

  private final EntityInsertionAdapter<RemoteAccountEntity> __insertionAdapterOfRemoteAccountEntity;

  private final SharedSQLiteStatement __preparedStmtOfDeleteById;

  public RemoteAccountDao_Impl(@NonNull final RoomDatabase __db) {
    this.__db = __db;
    this.__insertionAdapterOfRemoteAccountEntity = new EntityInsertionAdapter<RemoteAccountEntity>(__db) {
      @Override
      @NonNull
      protected String createQuery() {
        return "INSERT OR REPLACE INTO `remote_accounts` (`id`,`name`,`type`,`host`,`port`,`username`,`passwordOrToken`,`refreshToken`,`shareOrBasePath`,`useHttps`,`createdAt`) VALUES (?,?,?,?,?,?,?,?,?,?,?)";
      }

      @Override
      protected void bind(@NonNull final SupportSQLiteStatement statement,
          @NonNull final RemoteAccountEntity entity) {
        statement.bindString(1, entity.getId());
        statement.bindString(2, entity.getName());
        statement.bindString(3, entity.getType());
        statement.bindString(4, entity.getHost());
        statement.bindLong(5, entity.getPort());
        statement.bindString(6, entity.getUsername());
        statement.bindString(7, entity.getPasswordOrToken());
        statement.bindString(8, entity.getRefreshToken());
        statement.bindString(9, entity.getShareOrBasePath());
        final int _tmp = entity.getUseHttps() ? 1 : 0;
        statement.bindLong(10, _tmp);
        statement.bindLong(11, entity.getCreatedAt());
      }
    };
    this.__preparedStmtOfDeleteById = new SharedSQLiteStatement(__db) {
      @Override
      @NonNull
      public String createQuery() {
        final String _query = "DELETE FROM remote_accounts WHERE id = ?";
        return _query;
      }
    };
  }

  @Override
  public Object upsert(final RemoteAccountEntity account,
      final Continuation<? super Unit> $completion) {
    return CoroutinesRoom.execute(__db, true, new Callable<Unit>() {
      @Override
      @NonNull
      public Unit call() throws Exception {
        __db.beginTransaction();
        try {
          __insertionAdapterOfRemoteAccountEntity.insert(account);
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
  public Flow<List<RemoteAccountEntity>> observeAll() {
    final String _sql = "SELECT * FROM remote_accounts ORDER BY createdAt DESC";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    return CoroutinesRoom.createFlow(__db, false, new String[] {"remote_accounts"}, new Callable<List<RemoteAccountEntity>>() {
      @Override
      @NonNull
      public List<RemoteAccountEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfName = CursorUtil.getColumnIndexOrThrow(_cursor, "name");
          final int _cursorIndexOfType = CursorUtil.getColumnIndexOrThrow(_cursor, "type");
          final int _cursorIndexOfHost = CursorUtil.getColumnIndexOrThrow(_cursor, "host");
          final int _cursorIndexOfPort = CursorUtil.getColumnIndexOrThrow(_cursor, "port");
          final int _cursorIndexOfUsername = CursorUtil.getColumnIndexOrThrow(_cursor, "username");
          final int _cursorIndexOfPasswordOrToken = CursorUtil.getColumnIndexOrThrow(_cursor, "passwordOrToken");
          final int _cursorIndexOfRefreshToken = CursorUtil.getColumnIndexOrThrow(_cursor, "refreshToken");
          final int _cursorIndexOfShareOrBasePath = CursorUtil.getColumnIndexOrThrow(_cursor, "shareOrBasePath");
          final int _cursorIndexOfUseHttps = CursorUtil.getColumnIndexOrThrow(_cursor, "useHttps");
          final int _cursorIndexOfCreatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "createdAt");
          final List<RemoteAccountEntity> _result = new ArrayList<RemoteAccountEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final RemoteAccountEntity _item;
            final String _tmpId;
            _tmpId = _cursor.getString(_cursorIndexOfId);
            final String _tmpName;
            _tmpName = _cursor.getString(_cursorIndexOfName);
            final String _tmpType;
            _tmpType = _cursor.getString(_cursorIndexOfType);
            final String _tmpHost;
            _tmpHost = _cursor.getString(_cursorIndexOfHost);
            final int _tmpPort;
            _tmpPort = _cursor.getInt(_cursorIndexOfPort);
            final String _tmpUsername;
            _tmpUsername = _cursor.getString(_cursorIndexOfUsername);
            final String _tmpPasswordOrToken;
            _tmpPasswordOrToken = _cursor.getString(_cursorIndexOfPasswordOrToken);
            final String _tmpRefreshToken;
            _tmpRefreshToken = _cursor.getString(_cursorIndexOfRefreshToken);
            final String _tmpShareOrBasePath;
            _tmpShareOrBasePath = _cursor.getString(_cursorIndexOfShareOrBasePath);
            final boolean _tmpUseHttps;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfUseHttps);
            _tmpUseHttps = _tmp != 0;
            final long _tmpCreatedAt;
            _tmpCreatedAt = _cursor.getLong(_cursorIndexOfCreatedAt);
            _item = new RemoteAccountEntity(_tmpId,_tmpName,_tmpType,_tmpHost,_tmpPort,_tmpUsername,_tmpPasswordOrToken,_tmpRefreshToken,_tmpShareOrBasePath,_tmpUseHttps,_tmpCreatedAt);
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
  public Object getAll(final Continuation<? super List<RemoteAccountEntity>> $completion) {
    final String _sql = "SELECT * FROM remote_accounts";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 0);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<List<RemoteAccountEntity>>() {
      @Override
      @NonNull
      public List<RemoteAccountEntity> call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfName = CursorUtil.getColumnIndexOrThrow(_cursor, "name");
          final int _cursorIndexOfType = CursorUtil.getColumnIndexOrThrow(_cursor, "type");
          final int _cursorIndexOfHost = CursorUtil.getColumnIndexOrThrow(_cursor, "host");
          final int _cursorIndexOfPort = CursorUtil.getColumnIndexOrThrow(_cursor, "port");
          final int _cursorIndexOfUsername = CursorUtil.getColumnIndexOrThrow(_cursor, "username");
          final int _cursorIndexOfPasswordOrToken = CursorUtil.getColumnIndexOrThrow(_cursor, "passwordOrToken");
          final int _cursorIndexOfRefreshToken = CursorUtil.getColumnIndexOrThrow(_cursor, "refreshToken");
          final int _cursorIndexOfShareOrBasePath = CursorUtil.getColumnIndexOrThrow(_cursor, "shareOrBasePath");
          final int _cursorIndexOfUseHttps = CursorUtil.getColumnIndexOrThrow(_cursor, "useHttps");
          final int _cursorIndexOfCreatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "createdAt");
          final List<RemoteAccountEntity> _result = new ArrayList<RemoteAccountEntity>(_cursor.getCount());
          while (_cursor.moveToNext()) {
            final RemoteAccountEntity _item;
            final String _tmpId;
            _tmpId = _cursor.getString(_cursorIndexOfId);
            final String _tmpName;
            _tmpName = _cursor.getString(_cursorIndexOfName);
            final String _tmpType;
            _tmpType = _cursor.getString(_cursorIndexOfType);
            final String _tmpHost;
            _tmpHost = _cursor.getString(_cursorIndexOfHost);
            final int _tmpPort;
            _tmpPort = _cursor.getInt(_cursorIndexOfPort);
            final String _tmpUsername;
            _tmpUsername = _cursor.getString(_cursorIndexOfUsername);
            final String _tmpPasswordOrToken;
            _tmpPasswordOrToken = _cursor.getString(_cursorIndexOfPasswordOrToken);
            final String _tmpRefreshToken;
            _tmpRefreshToken = _cursor.getString(_cursorIndexOfRefreshToken);
            final String _tmpShareOrBasePath;
            _tmpShareOrBasePath = _cursor.getString(_cursorIndexOfShareOrBasePath);
            final boolean _tmpUseHttps;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfUseHttps);
            _tmpUseHttps = _tmp != 0;
            final long _tmpCreatedAt;
            _tmpCreatedAt = _cursor.getLong(_cursorIndexOfCreatedAt);
            _item = new RemoteAccountEntity(_tmpId,_tmpName,_tmpType,_tmpHost,_tmpPort,_tmpUsername,_tmpPasswordOrToken,_tmpRefreshToken,_tmpShareOrBasePath,_tmpUseHttps,_tmpCreatedAt);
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
  public Object getById(final String id,
      final Continuation<? super RemoteAccountEntity> $completion) {
    final String _sql = "SELECT * FROM remote_accounts WHERE id = ?";
    final RoomSQLiteQuery _statement = RoomSQLiteQuery.acquire(_sql, 1);
    int _argIndex = 1;
    _statement.bindString(_argIndex, id);
    final CancellationSignal _cancellationSignal = DBUtil.createCancellationSignal();
    return CoroutinesRoom.execute(__db, false, _cancellationSignal, new Callable<RemoteAccountEntity>() {
      @Override
      @Nullable
      public RemoteAccountEntity call() throws Exception {
        final Cursor _cursor = DBUtil.query(__db, _statement, false, null);
        try {
          final int _cursorIndexOfId = CursorUtil.getColumnIndexOrThrow(_cursor, "id");
          final int _cursorIndexOfName = CursorUtil.getColumnIndexOrThrow(_cursor, "name");
          final int _cursorIndexOfType = CursorUtil.getColumnIndexOrThrow(_cursor, "type");
          final int _cursorIndexOfHost = CursorUtil.getColumnIndexOrThrow(_cursor, "host");
          final int _cursorIndexOfPort = CursorUtil.getColumnIndexOrThrow(_cursor, "port");
          final int _cursorIndexOfUsername = CursorUtil.getColumnIndexOrThrow(_cursor, "username");
          final int _cursorIndexOfPasswordOrToken = CursorUtil.getColumnIndexOrThrow(_cursor, "passwordOrToken");
          final int _cursorIndexOfRefreshToken = CursorUtil.getColumnIndexOrThrow(_cursor, "refreshToken");
          final int _cursorIndexOfShareOrBasePath = CursorUtil.getColumnIndexOrThrow(_cursor, "shareOrBasePath");
          final int _cursorIndexOfUseHttps = CursorUtil.getColumnIndexOrThrow(_cursor, "useHttps");
          final int _cursorIndexOfCreatedAt = CursorUtil.getColumnIndexOrThrow(_cursor, "createdAt");
          final RemoteAccountEntity _result;
          if (_cursor.moveToFirst()) {
            final String _tmpId;
            _tmpId = _cursor.getString(_cursorIndexOfId);
            final String _tmpName;
            _tmpName = _cursor.getString(_cursorIndexOfName);
            final String _tmpType;
            _tmpType = _cursor.getString(_cursorIndexOfType);
            final String _tmpHost;
            _tmpHost = _cursor.getString(_cursorIndexOfHost);
            final int _tmpPort;
            _tmpPort = _cursor.getInt(_cursorIndexOfPort);
            final String _tmpUsername;
            _tmpUsername = _cursor.getString(_cursorIndexOfUsername);
            final String _tmpPasswordOrToken;
            _tmpPasswordOrToken = _cursor.getString(_cursorIndexOfPasswordOrToken);
            final String _tmpRefreshToken;
            _tmpRefreshToken = _cursor.getString(_cursorIndexOfRefreshToken);
            final String _tmpShareOrBasePath;
            _tmpShareOrBasePath = _cursor.getString(_cursorIndexOfShareOrBasePath);
            final boolean _tmpUseHttps;
            final int _tmp;
            _tmp = _cursor.getInt(_cursorIndexOfUseHttps);
            _tmpUseHttps = _tmp != 0;
            final long _tmpCreatedAt;
            _tmpCreatedAt = _cursor.getLong(_cursorIndexOfCreatedAt);
            _result = new RemoteAccountEntity(_tmpId,_tmpName,_tmpType,_tmpHost,_tmpPort,_tmpUsername,_tmpPasswordOrToken,_tmpRefreshToken,_tmpShareOrBasePath,_tmpUseHttps,_tmpCreatedAt);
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
