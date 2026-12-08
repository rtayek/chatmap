package chatmap.presentation.cli;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import chatmap.app.bootstrap.ChatMapPaths;
import chatmap.app.bootstrap.LoggingBootstrap;
import chatmap.application.service.LedgerAuditService;
import chatmap.application.service.WorkerLifecycleService.WorkerAssignmentInput;
import chatmap.domain.WorkerLifecycleState;
import chatmap.presentation.cli.CliBootstrap.CliContext;

class LedgerAuditCliTest {

    @TempDir
    Path home;

    private String originalLogDirectory;

    @BeforeEach
    void rememberLogDirectoryProperty() {
        originalLogDirectory = System.getProperty(LoggingBootstrap.LOG_DIRECTORY_PROPERTY);
    }

    @AfterEach
    void releaseLogFileAndRestoreProperty() {
        LoggingBootstrap.initializeTemporaryFallback();
        if (originalLogDirectory == null) {
            System.clearProperty(LoggingBootstrap.LOG_DIRECTORY_PROPERTY);
        } else {
            System.setProperty(LoggingBootstrap.LOG_DIRECTORY_PROPERTY, originalLogDirectory);
        }
    }

    @Test
    void verifyPassesOnRecordedRunAndReportsTheHead() throws Exception {
        recordRun();

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int status = LedgerAuditCli.run(ChatMapPaths.parse(List.of("--home", home.toString(), "verify")),
                new PrintStream(out, true, StandardCharsets.UTF_8));

        String output = out.toString(StandardCharsets.UTF_8);
        assertEquals(0, status, output);
        assertTrue(output.startsWith("LEDGER VERIFICATION PASSED\n"), output);
        assertTrue(output.contains("entries=4\n"), output);
        assertTrue(output.contains("backfilled=0\n"), output);
        assertTrue(output.matches("(?s).*head=[0-9a-f]{64}\n.*"), output);
    }

    @Test
    void exportWritesTheDeterministicExportAndRefusesToOverwrite() throws Exception {
        recordRun();
        Path exportFile = home.resolve("ledger-export.tsv");

        ByteArrayOutputStream out = new ByteArrayOutputStream();
        int status = LedgerAuditCli.run(ChatMapPaths.parse(List.of("--home", home.toString(), "export",
                exportFile.toString())), new PrintStream(out, true, StandardCharsets.UTF_8));

        assertEquals(0, status);
        String export = Files.readString(exportFile, StandardCharsets.UTF_8);
        assertTrue(export.startsWith(LedgerAuditService.exportHeader + "\n"), export);
        assertEquals(5, export.lines().count());
        assertThrows(IllegalArgumentException.class, () -> LedgerAuditCli.run(ChatMapPaths.parse(List.of("--home",
                home.toString(), "export", exportFile.toString())), new PrintStream(new ByteArrayOutputStream())));
    }

    @Test
    void rejectsUnknownCommand() {
        assertThrows(IllegalArgumentException.class, () -> LedgerAuditCli.run(
                ChatMapPaths.parse(List.of("--home", home.toString(), "audit")),
                new PrintStream(new ByteArrayOutputStream())));
    }

    private void recordRun() throws Exception {
        try (CliContext context = CliBootstrap.open(ChatMapPaths.parse(List.of("--home", home.toString())))) {
            var lifecycle = context.services().workerLifecycleService();
            var assignment = lifecycle.createAssignment(new WorkerAssignmentInput("Task", "Files", "Tools",
                    "Constraints", "Done", "Escalate"));
            var session = lifecycle.createSession(assignment.id(), "worker");
            lifecycle.transition(session.id(), WorkerLifecycleState.WORKING);
        }
    }
}
