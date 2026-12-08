package chatmap.application.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import chatmap.application.service.WorkerLifecycleService.WorkerAssignmentInput;
import chatmap.domain.WorkerLifecycleState;
import chatmap.infrastructure.persistence.sqlite.Database;
import chatmap.infrastructure.persistence.sqlite.LedgerAuditRepository;
import chatmap.infrastructure.persistence.sqlite.TransactionRunner;
import chatmap.infrastructure.persistence.sqlite.WorkerLifecycleRepository;

class LedgerExportScriptTest {

    private static final Path script = Path.of("verify-ledger-export.sh").toAbsolutePath();

    @TempDir
    Path tempDir;

    @Test
    void standaloneScriptAcceptsGenuineExportAndRejectsTamperedOne() throws Exception {
        assumeTrue(shellAvailable(), "sh with sha256sum or shasum is not on PATH");
        String export = exportOfRecordedRun();
        Path genuine = write("genuine.tsv", export);
        Path tampered = write("tampered.tsv", export.replaceFirst("\tinsert\t", "\tupdate\t"));

        Result passed = runScript(genuine);
        Result failed = runScript(tampered);

        assertEquals(0, passed.status(), passed.output());
        assertTrue(passed.output().startsWith("PASSED entries=7 head="), passed.output());
        assertEquals(1, failed.status(), failed.output());
        assertTrue(failed.output().contains("sequence 1: entry hash does not match its content"), failed.output());
        assertTrue(failed.output().contains("FAILED"), failed.output());
    }

    @Test
    void standaloneScriptRejectsCarriageReturns() throws Exception {
        assumeTrue(shellAvailable(), "sh with sha256sum or shasum is not on PATH");
        Path converted = write("crlf.tsv", exportOfRecordedRun().replace("\n", "\r\n")
                .replaceFirst("\r\n", "\n"));

        Result failed = runScript(converted);

        assertEquals(1, failed.status(), failed.output());
        assertTrue(failed.output().contains("carriage return"), failed.output());
    }

    @Test
    void standaloneScriptCountsFinalLineWithoutTrailingNewline() throws Exception {
        assumeTrue(shellAvailable(), "sh with sha256sum or shasum is not on PATH");
        String export = exportOfRecordedRun();
        Path unterminated = write("unterminated.tsv", export.substring(0, export.length() - 1));

        Result terminated = runScript(write("terminated.tsv", export));
        Result result = runScript(unterminated);

        assertEquals(0, result.status(), result.output());
        assertEquals(terminated.output(), result.output());
    }

    private static String exportOfRecordedRun() throws Exception {
        try (Connection conn = new Database("jdbc:sqlite::memory:").openAndInitialize()) {
            Clock clock = Clock.fixed(Instant.parse("2026-12-07T12:00:00Z"), ZoneOffset.UTC);
            WorkerLifecycleService workers = new WorkerLifecycleService(new WorkerLifecycleRepository(conn, clock),
                    new TransactionRunner(conn), clock);
            var assignment = workers.createAssignment(new WorkerAssignmentInput("Grüße\tand \"quotes\"", "src",
                    "Gradle", "No push", "Tests pass", "Ask Ray"));
            var session = workers.createSession(assignment.id(), "claude-worker");
            workers.transition(session.id(), WorkerLifecycleState.WORKING);
            workers.addArtifact(session.id(), "patch", "file://patch.diff", "multi\nline");
            workers.transition(session.id(), WorkerLifecycleState.COMPLETED);
            return new LedgerAuditService(new LedgerAuditRepository(conn)).export();
        }
    }

    private Path write(String name, String content) throws IOException {
        Path file = tempDir.resolve(name);
        Files.writeString(file, content, StandardCharsets.UTF_8);
        return file;
    }

    private static boolean shellAvailable() {
        try {
            return run("sh", "-c", "command -v sha256sum || command -v shasum").status() == 0;
        } catch (IOException | InterruptedException unavailable) {
            return false;
        }
    }

    private static Result runScript(Path exportFile) throws IOException, InterruptedException {
        return run("sh", script.toString().replace('\\', '/'), exportFile.toString().replace('\\', '/'));
    }

    private static Result run(String... command) throws IOException, InterruptedException {
        Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
        String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
        if (!process.waitFor(30, TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new IOException("timed out: " + String.join(" ", command));
        }
        return new Result(process.exitValue(), output);
    }

    private record Result(int status, String output) {
    }
}
