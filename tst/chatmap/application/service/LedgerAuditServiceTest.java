package chatmap.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.sql.Connection;
import java.sql.Statement;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import chatmap.application.service.WorkerLifecycleService.WorkerAssignmentInput;
import chatmap.domain.LedgerChain;
import chatmap.domain.LedgerEntry;
import chatmap.domain.LedgerVerification;
import chatmap.domain.WorkerLifecycleState;
import chatmap.domain.WorkerSession;
import chatmap.infrastructure.persistence.sqlite.Database;
import chatmap.infrastructure.persistence.sqlite.LedgerAuditRepository;
import chatmap.infrastructure.persistence.sqlite.TransactionRunner;
import chatmap.infrastructure.persistence.sqlite.WorkerLifecycleRepository;

class LedgerAuditServiceTest {
    private Connection conn;
    private WorkerLifecycleService workers;
    private LedgerAuditService audit;

    @BeforeEach
    void setUp() throws Exception {
        conn = new Database("jdbc:sqlite::memory:").openAndInitialize();
        Clock clock = Clock.fixed(Instant.parse("2026-12-07T12:00:00Z"), ZoneOffset.UTC);
        workers = new WorkerLifecycleService(new WorkerLifecycleRepository(conn, clock), new TransactionRunner(conn),
                clock);
        audit = new LedgerAuditService(new LedgerAuditRepository(conn));
    }

    @AfterEach
    void tearDown() throws Exception {
        conn.close();
    }

    @Test
    void recordedRunPassesVerification() {
        recordRun();

        LedgerVerification verification = audit.verify();

        assertEquals(List.of(), verification.problems());
        assertTrue(verification.passed());
        assertEquals(7, verification.entries());
        assertEquals(0, verification.backfilledEntries());
        assertFalse(verification.headHash().equals(LedgerChain.genesisHash));
    }

    @Test
    void emptyLedgerPassesWithGenesisHead() {
        LedgerVerification verification = audit.verify();

        assertTrue(verification.passed());
        assertEquals(0, verification.entries());
        assertEquals(LedgerChain.genesisHash, verification.headHash());
    }

    @Test
    void rowEditedOutsideTheJournalIsReported() throws Exception {
        WorkerSession session = recordRun();
        execute("UPDATE workerSessions SET workerIdentity = 'impostor' WHERE id = " + session.id());

        LedgerVerification verification = audit.verify();

        assertFalse(verification.passed());
        assertEquals(List.of("workerSessions/" + session.id() + ": row differs from its latest journal entry"),
                verification.problems());
    }

    @Test
    void rowInsertedOutsideTheJournalIsReported() throws Exception {
        WorkerSession session = recordRun();
        execute("INSERT INTO workerArtifacts (sessionId, label, location, createdAt) VALUES ("
                + session.id() + ", 'sneaky', 'file://x', '2026-12-07T00:00:00Z')");

        assertEquals(List.of("workerArtifacts/2: row is not in the journal"), audit.verify().problems());
    }

    @Test
    void rowDeletedOutsideTheJournalIsReported() throws Exception {
        recordRun();
        execute("DELETE FROM workerArtifacts WHERE id = 1");

        assertEquals(List.of("workerArtifacts/1: journaled row is missing"), audit.verify().problems());
    }

    @Test
    void journalEditedPastItsTriggersIsReported() throws Exception {
        recordRun();
        execute("DROP TRIGGER ledgerJournalNoUpdate");
        execute("UPDATE ledgerJournal SET payload = replace(payload, 'Build ledger', 'Forged') WHERE sequence = 1");

        List<String> problems = audit.verify().problems();

        assertTrue(problems.contains("sequence 1: entry hash does not match its content"), problems.toString());
        assertTrue(problems.contains("workerAssignments/1: row differs from its latest journal entry"),
                problems.toString());
    }

    @Test
    void exportIsDeterministicAndVerifiesFromItsLinesAlone() {
        recordRun();

        String export = audit.export();
        List<String> lines = export.lines().toList();
        List<LedgerEntry> parsed = lines.subList(1, lines.size()).stream().map(LedgerEntry::parse).toList();

        assertEquals(export, audit.export());
        assertEquals(LedgerAuditService.exportHeader, lines.get(0));
        assertTrue(export.endsWith("\n"));
        assertFalse(export.contains("\r"));
        assertEquals(List.of(), LedgerChain.problems(parsed));
        assertEquals(audit.verify().headHash(), LedgerChain.headHash(parsed));
    }

    private WorkerSession recordRun() {
        var assignment = workers.createAssignment(new WorkerAssignmentInput("Build ledger", "src", "Gradle",
                "No push", "Tests pass", "Ask Ray"));
        WorkerSession session = workers.createSession(assignment.id(), "claude");
        workers.transition(session.id(), WorkerLifecycleState.WORKING);
        workers.addArtifact(session.id(), "patch", "file://patch.diff", "the change");
        return workers.transition(session.id(), WorkerLifecycleState.COMPLETED);
    }

    private void execute(String sql) throws Exception {
        try (Statement st = conn.createStatement()) {
            st.execute(sql);
        }
    }
}
