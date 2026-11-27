package chatmap.infrastructure.persistence.sqlite;

import java.sql.SQLException;

import org.sqlite.SQLiteErrorCode;
import org.sqlite.SQLiteException;

import chatmap.application.port.persistence.StorageConflictException;
import chatmap.application.port.persistence.StorageException;

final class SqliteStorage {

    private SqliteStorage() {
    }

    static <T> T call(SqlWork<T> work) {
        try {
            return work.run();
        } catch (SQLException failure) {
            throw translate(failure);
        }
    }

    static void run(SqlAction action) {
        call(() -> {
            action.run();
            return null;
        });
    }

    static StorageException translate(SQLException failure) {
        if (failure instanceof SQLiteException sqliteFailure
                && sqliteFailure.getResultCode() == SQLiteErrorCode.SQLITE_CONSTRAINT_UNIQUE) {
            return new StorageConflictException(failure.getMessage(), failure);
        }
        return new StorageException(failure.getMessage(), failure);
    }

    @FunctionalInterface
    interface SqlWork<T> {
        T run() throws SQLException;
    }

    @FunctionalInterface
    interface SqlAction {
        void run() throws SQLException;
    }
}
