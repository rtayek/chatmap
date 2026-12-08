package chatmap.infrastructure.persistence.sqlite;

import java.sql.Connection;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import chatmap.application.port.persistence.LedgerAuditStore;
import chatmap.domain.LedgerEntry;
import chatmap.domain.LedgerRecordKey;

/** SQLite reads of the ledger journal and the worker-lifecycle rows it attests. */
public final class LedgerAuditRepository implements LedgerAuditStore {

    public LedgerAuditRepository(Connection conn) {
        this.conn = Objects.requireNonNull(conn, "conn");
    }

    @Override
    public List<LedgerEntry> journal() {
        return SqliteStorage.call(() -> {
            synchronized (conn) {
                return LedgerJournal.readAll(conn);
            }
        });
    }

    @Override
    public Map<LedgerRecordKey, String> currentPayloads() {
        return SqliteStorage.call(() -> {
            synchronized (conn) {
                return LedgerJournal.currentPayloads(conn);
            }
        });
    }

    private final Connection conn;
}
