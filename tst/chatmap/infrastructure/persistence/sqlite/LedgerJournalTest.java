package chatmap.infrastructure.persistence.sqlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import java.sql.Connection;
import java.sql.SQLException;
import java.sql.Statement;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import chatmap.application.port.persistence.StorageException;
import chatmap.domain.LedgerChain;
import chatmap.domain.LedgerEntry;
import chatmap.domain.LedgerRecordKey;
import chatmap.domain.WorkerArtifact;
import chatmap.domain.WorkerAssignment;
import chatmap.domain.WorkerLifecycleEvent;
import chatmap.domain.WorkerLifecycleState;
import chatmap.domain.WorkerSemanticHandoff;
import chatmap.domain.WorkerSession;

class LedgerJournalTest {

    @TempDir
    Path tempDir;

    @Test
    void everyLifecycleWriteAppendsOneVerifiableEntry() throws Exception {
        try (Connection conn = new Database("jdbc:sqlite::memory:").openAndInitialize()) {
            WorkerLifecycleRepository workers = new WorkerLifecycleRepository(conn, fixedClock());
            recordOneRun(workers);

            List<LedgerEntry> journal = new LedgerAuditRepository(conn).journal();

            assertEquals(List.of("workerAssignments", "workerSessions", "workerLifecycleEvents", "workerSessions",
                    "workerArtifacts", "workerSemanticHandoffs"),
                    journal.stream().map(LedgerEntry::entity).toList());
            assertEquals(List.of("insert", "insert", "insert", "update", "insert", "insert"),
                    journal.stream().map(LedgerEntry::operation).toList());
            assertTrue(journal.stream().allMatch(entry -> entry.origin().equals(LedgerEntry.recorded)));
            assertTrue(journal.stream().allMatch(entry -> entry.recordedAt().equals("2026-12-07T12:00:00Z")));
            assertEquals(List.of(), LedgerChain.problems(journal));
        }
    }

    @Test
    void journalPayloadIsTheCanonicalRowAfterTheWrite() throws Exception {
        try (Connection conn = new Database("jdbc:sqlite::memory:").openAndInitialize()) {
            WorkerLifecycleRepository workers = new WorkerLifecycleRepository(conn, fixedClock());
            recordOneRun(workers);

            LedgerEntry sessionUpdate = new LedgerAuditRepository(conn).journal().get(3);

            assertEquals("{\"id\":1,\"assignmentId\":1,\"workerIdentity\":\"worker \\\"one\\\"\","
                    + "\"lifecycleState\":\"WORKING\",\"createdAt\":\"2026-12-07T00:00:00Z\","
                    + "\"updatedAt\":\"2026-12-07T00:00:01Z\"}", sessionUpdate.payload());
            assertEquals(sessionUpdate.payload(),
                    new LedgerAuditRepository(conn).currentPayloads().get(new LedgerRecordKey("workerSessions", 1)));
        }
    }

    @Test
    void journalRejectsUpdateAndDelete() throws Exception {
        try (Connection conn = new Database("jdbc:sqlite::memory:").openAndInitialize()) {
            recordOneRun(new WorkerLifecycleRepository(conn, fixedClock()));

            try (Statement st = conn.createStatement()) {
                SQLException update = assertThrows(SQLException.class,
                        () -> st.execute("UPDATE ledgerJournal SET payload = '{}' WHERE sequence = 1"));
                assertTrue(update.getMessage().contains("append-only"), update.getMessage());
                SQLException delete = assertThrows(SQLException.class,
                        () -> st.execute("DELETE FROM ledgerJournal WHERE sequence = 1"));
                assertTrue(delete.getMessage().contains("append-only"), delete.getMessage());
            }
        }
    }

    @Test
    void failedLedgerWriteLeavesNoJournalEntry() throws Exception {
        try (Connection conn = new Database("jdbc:sqlite::memory:").openAndInitialize()) {
            WorkerLifecycleRepository workers = new WorkerLifecycleRepository(conn, fixedClock());

            assertThrows(StorageException.class, () -> workers.insertSession(new WorkerSession(0, 404, "worker",
                    WorkerLifecycleState.QUEUED, "2026-12-07T00:00:00Z", "2026-12-07T00:00:00Z")));

            assertEquals(List.of(), new LedgerAuditRepository(conn).journal());
            assertTrue(conn.getAutoCommit());
        }
    }

    @Test
    void writeInsideCallerTransactionRollsBackWithIt() throws Exception {
        try (Connection conn = new Database("jdbc:sqlite::memory:").openAndInitialize()) {
            WorkerLifecycleRepository workers = new WorkerLifecycleRepository(conn, fixedClock());
            TransactionRunner transactions = new TransactionRunner(conn);

            assertThrows(IllegalStateException.class, () -> transactions.inTransaction(() -> {
                workers.insertAssignment(assignment());
                throw new IllegalStateException("caller aborts");
            }));

            assertEquals(List.of(), new LedgerAuditRepository(conn).journal());
            assertTrue(new LedgerAuditRepository(conn).currentPayloads().isEmpty());
        }
    }

    @Test
    void migrationBackfillsPreexistingRowsOnceAndMarksThem() throws Exception {
        String url = "jdbc:sqlite:" + tempDir.resolve("chatmap.db");
        try (Connection conn = new Database(url).openAndInitialize(); Statement st = conn.createStatement()) {
            st.execute("DROP TABLE ledgerJournal");
            st.execute("INSERT INTO workerAssignments (task, contextAndFiles, availableTools, "
                    + "constraintsAndPermissions, definitionOfDone, escalationBehavior, createdAt) "
                    + "VALUES ('Old task', 'f', 't', 'c', 'd', 'e', '2026-09-01T00:00:00Z')");
            st.execute("INSERT INTO workerSessions (assignmentId, workerIdentity, lifecycleState, createdAt, "
                    + "updatedAt) VALUES (1, 'old worker', 'COMPLETED', '2026-09-01T00:00:00Z', "
                    + "'2026-09-01T01:00:00Z')");
        }

        try (Connection conn = new Database(url).openAndInitialize()) {
            List<LedgerEntry> journal = new LedgerAuditRepository(conn).journal();
            assertEquals(List.of("workerAssignments", "workerSessions"),
                    journal.stream().map(LedgerEntry::entity).toList());
            assertTrue(journal.stream().allMatch(entry -> entry.origin().equals(LedgerEntry.backfilled)));
            assertEquals(List.of(), LedgerChain.problems(journal));
        }

        try (Connection conn = new Database(url).openAndInitialize()) {
            assertEquals(2, new LedgerAuditRepository(conn).journal().size());
        }
    }

    @Test
    void rowsWrittenAroundTheRepositoryAfterTheJournalExistsAreNotBackfilled() throws Exception {
        String url = "jdbc:sqlite:" + tempDir.resolve("chatmap.db");
        try (Connection conn = new Database(url).openAndInitialize(); Statement st = conn.createStatement()) {
            st.execute("INSERT INTO workerAssignments (task, contextAndFiles, availableTools, "
                    + "constraintsAndPermissions, definitionOfDone, escalationBehavior, createdAt) "
                    + "VALUES ('Forged task', 'f', 't', 'c', 'd', 'e', '2026-12-08T00:00:00Z')");
        }

        try (Connection conn = new Database(url).openAndInitialize()) {
            LedgerAuditRepository ledger = new LedgerAuditRepository(conn);
            assertEquals(List.of(), ledger.journal());
            assertEquals(1, ledger.currentPayloads().size());
        }
    }

    @Test
    void journalRejectsASecondEntryClaimingTheSamePreviousHash() throws Exception {
        try (Connection conn = new Database("jdbc:sqlite::memory:").openAndInitialize();
                Statement st = conn.createStatement()) {
            recordOneRun(new WorkerLifecycleRepository(conn, fixedClock()));

            SQLException fork = assertThrows(SQLException.class, () -> st.execute(
                    "INSERT INTO ledgerJournal (sequence, recordedAt, origin, entity, entityId, operation, "
                            + "previousHash, payload, entryHash) VALUES (99, '2026-12-08T00:00:00Z', 'recorded', "
                            + "'workerSessions', 1, 'update', '" + LedgerChain.genesisHash + "', '{}', 'fork')"));
            assertTrue(fork.getMessage().contains("UNIQUE"), fork.getMessage());
            assertEquals(6, new LedgerAuditRepository(conn).journal().size());
        }
    }

    @Test
    void ledgerCodeLeavesTheCallersConnectionOpen() throws Exception {
        try (Connection conn = new Database("jdbc:sqlite::memory:").openAndInitialize()) {
            recordOneRun(new WorkerLifecycleRepository(conn, fixedClock()));
            LedgerAuditRepository ledger = new LedgerAuditRepository(conn);
            ledger.journal();
            ledger.currentPayloads();
            Database.applyMigrations(conn);

            assertFalse(conn.isClosed());
            assertEquals(6, ledger.journal().size());
        }
    }

    static void recordOneRun(WorkerLifecycleRepository workers) {
        WorkerAssignment assignment = workers.insertAssignment(assignment());
        WorkerSession session = workers.insertSession(new WorkerSession(0, assignment.id(), "worker \"one\"",
                WorkerLifecycleState.QUEUED, "2026-12-07T00:00:00Z", "2026-12-07T00:00:00Z"));
        workers.insertEvent(new WorkerLifecycleEvent(0, session.id(), WorkerLifecycleState.QUEUED,
                WorkerLifecycleState.WORKING, null, null, null, "2026-12-07T00:00:01Z"));
        workers.updateSessionState(session.id(), WorkerLifecycleState.WORKING, "2026-12-07T00:00:01Z");
        workers.insertArtifact(new WorkerArtifact(0, session.id(), "patch", "file://patch.diff", null,
                "2026-12-07T00:00:02Z"));
        workers.insertHandoff(new WorkerSemanticHandoff(0, session.id(), "Done", "Kept scope", "patch",
                "None", "None", "Review", null, null, null, null, null, null, "2026-12-07T00:00:03Z"));
    }

    static Clock fixedClock() {
        return Clock.fixed(Instant.parse("2026-12-07T12:00:00Z"), ZoneOffset.UTC);
    }

    private static WorkerAssignment assignment() {
        return new WorkerAssignment(0, null, "Task\twith tab", "Files", "Tools", "Constraints", "Done",
                "Escalate", "2026-12-07T00:00:00Z");
    }
}
