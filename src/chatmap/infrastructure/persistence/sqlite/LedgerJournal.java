package chatmap.infrastructure.persistence.sqlite;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.ResultSetMetaData;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import chatmap.domain.LedgerChain;
import chatmap.domain.LedgerEntry;
import chatmap.domain.LedgerRecordKey;

/** Appends and reads the hash-chained journal of worker-lifecycle writes. */
final class LedgerJournal {

    static final List<String> ledgerTables = List.of("workerAssignments", "workerSessions",
            "workerLifecycleEvents", "workerArtifacts", "workerSemanticHandoffs");

    private LedgerJournal() {
    }

    static void createTable(Statement st) throws SQLException {
        st.execute("CREATE TABLE IF NOT EXISTS ledgerJournal ("
                + "sequence INTEGER PRIMARY KEY, "
                + "recordedAt TEXT NOT NULL, "
                + "origin TEXT NOT NULL CHECK (origin IN ('recorded', 'backfilled')), "
                + "entity TEXT NOT NULL, "
                + "entityId INTEGER NOT NULL, "
                + "operation TEXT NOT NULL CHECK (operation IN ('insert', 'update')), "
                + "previousHash TEXT NOT NULL UNIQUE, "
                + "payload TEXT NOT NULL, "
                + "entryHash TEXT NOT NULL UNIQUE)");
        st.execute("CREATE TRIGGER IF NOT EXISTS ledgerJournalNoUpdate BEFORE UPDATE ON ledgerJournal "
                + "BEGIN SELECT RAISE(ABORT, 'ledgerJournal is append-only'); END");
        st.execute("CREATE TRIGGER IF NOT EXISTS ledgerJournalNoDelete BEFORE DELETE ON ledgerJournal "
                + "BEGIN SELECT RAISE(ABORT, 'ledgerJournal is append-only'); END");
    }

    static void append(Connection conn, Clock clock, String origin, String table, long id, String operation)
            throws SQLException {
        String payload = canonicalRow(conn, table, id);
        long sequence = 1;
        String previousHash = LedgerChain.genesisHash;
        try (Statement st = conn.createStatement();
                ResultSet rs = st.executeQuery(
                        "SELECT sequence, entryHash FROM ledgerJournal ORDER BY sequence DESC LIMIT 1")) {
            if (rs.next()) {
                sequence = rs.getLong("sequence") + 1;
                previousHash = rs.getString("entryHash");
            }
        }
        LedgerEntry entry = LedgerEntry.linked(sequence, clock.instant().truncatedTo(ChronoUnit.MILLIS).toString(),
                origin, table, id, operation, previousHash, payload);
        try (PreparedStatement ps = conn.prepareStatement("INSERT INTO ledgerJournal (sequence, recordedAt, "
                + "origin, entity, entityId, operation, previousHash, payload, entryHash) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            ps.setLong(1, entry.sequence());
            ps.setString(2, entry.recordedAt());
            ps.setString(3, entry.origin());
            ps.setString(4, entry.entity());
            ps.setLong(5, entry.entityId());
            ps.setString(6, entry.operation());
            ps.setString(7, entry.previousHash());
            ps.setString(8, entry.payload());
            ps.setString(9, entry.entryHash());
            ps.executeUpdate();
        }
    }

    static List<LedgerEntry> readAll(Connection conn) throws SQLException {
        List<LedgerEntry> entries = new ArrayList<>();
        try (Statement st = conn.createStatement();
                ResultSet rs = st.executeQuery("SELECT sequence, recordedAt, origin, entity, entityId, operation, "
                        + "previousHash, payload, entryHash FROM ledgerJournal ORDER BY sequence")) {
            while (rs.next()) {
                entries.add(new LedgerEntry(rs.getLong("sequence"), rs.getString("recordedAt"),
                        rs.getString("origin"), rs.getString("entity"), rs.getLong("entityId"),
                        rs.getString("operation"), rs.getString("previousHash"), rs.getString("payload"),
                        rs.getString("entryHash")));
            }
        }
        return entries;
    }

    static Map<LedgerRecordKey, String> currentPayloads(Connection conn) throws SQLException {
        Map<LedgerRecordKey, String> payloads = new LinkedHashMap<>();
        for (String table : ledgerTables) {
            try (Statement st = conn.createStatement();
                    ResultSet rs = st.executeQuery("SELECT * FROM " + table + " ORDER BY id")) {
                while (rs.next()) {
                    payloads.put(new LedgerRecordKey(table, rs.getLong("id")), canonicalJson(rs));
                }
            }
        }
        return payloads;
    }

    static void backfillIfEmpty(Connection conn, Clock clock) throws SQLException {
        try (Statement st = conn.createStatement();
                ResultSet rs = st.executeQuery("SELECT COUNT(*) FROM ledgerJournal")) {
            if (rs.next() && rs.getLong(1) > 0) {
                return;
            }
        }
        for (LedgerRecordKey key : currentPayloads(conn).keySet()) {
            append(conn, clock, LedgerEntry.backfilled, key.entity(), key.entityId(), LedgerEntry.insert);
        }
    }

    private static String canonicalRow(Connection conn, String table, long id) throws SQLException {
        if (!ledgerTables.contains(table)) {
            throw new IllegalArgumentException("Not a ledger table: " + table);
        }
        try (PreparedStatement ps = conn.prepareStatement("SELECT * FROM " + table + " WHERE id = ?")) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new SQLException("Cannot journal missing row " + table + "/" + id);
                }
                return canonicalJson(rs);
            }
        }
    }

    private static String canonicalJson(ResultSet rs) throws SQLException {
        ResultSetMetaData metaData = rs.getMetaData();
        StringBuilder json = new StringBuilder("{");
        for (int column = 1; column <= metaData.getColumnCount(); column++) {
            if (column > 1) {
                json.append(',');
            }
            appendString(json, metaData.getColumnName(column));
            json.append(':');
            Object value = rs.getObject(column);
            if (value == null) {
                json.append("null");
            } else if (value instanceof Number number) {
                json.append(number);
            } else {
                appendString(json, value.toString());
            }
        }
        return json.append('}').toString();
    }

    private static void appendString(StringBuilder json, String text) {
        json.append('"');
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            switch (c) {
                case '"' -> json.append("\\\"");
                case '\\' -> json.append("\\\\");
                case '\n' -> json.append("\\n");
                case '\r' -> json.append("\\r");
                case '\t' -> json.append("\\t");
                case '\b' -> json.append("\\b");
                case '\f' -> json.append("\\f");
                default -> {
                    if (c < 0x20) {
                        json.append(String.format("\\u%04x", (int) c));
                    } else {
                        json.append(c);
                    }
                }
            }
        }
        json.append('"');
    }
}
