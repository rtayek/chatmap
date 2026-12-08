package chatmap.infrastructure.persistence.sqlite;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ParallelLedgerRecordHarnessTest {

    @TempDir
    Path tempDir;

    @Test
    void artifactDescriptionStartsWithTheReportsContentHash() throws Exception {
        Path report = Files.writeString(tempDir.resolve("worker-1.md"), "# Worker 1 report\nbody\n");

        String description = ParallelLedgerRecordHarness.artifactDescription(report);

        assertEquals("sha256=64468f43d623419019ee3d95114aec0d93a6222d1c49937344745434d427b35f Worker 1 report",
                description);
        assertTrue(ParallelLedgerRecordHarness.artifactMatches(description, report));
    }

    @Test
    void anEditedReportNoLongerMatchesItsRecordedDescription() throws Exception {
        Path report = Files.writeString(tempDir.resolve("worker-1.md"), "# Worker 1 report\nbody\n");
        String description = ParallelLedgerRecordHarness.artifactDescription(report);

        Files.writeString(report, "# Worker 1 report\nrewritten body\n");

        assertFalse(ParallelLedgerRecordHarness.artifactMatches(description, report));
    }

    @Test
    void recordsAFreshHomeAndStoresEachReportsHash() throws Exception {
        Path reports = writeReports();
        Path home = tempDir.resolve("home");

        new ParallelLedgerRecordHarness().run(home, reports, "2026-12-08T00:00:00Z", "abc123", 0);

        try (Connection conn = new Database("jdbc:sqlite:" + home.resolve("chatmap.db")).openAndInitialize();
                Statement st = conn.createStatement();
                ResultSet rs = st.executeQuery("SELECT description FROM workerArtifacts ORDER BY id")) {
            List<String> descriptions = new ArrayList<>();
            while (rs.next()) {
                descriptions.add(rs.getString(1));
            }
            assertEquals(4, descriptions.size());
            assertTrue(descriptions.stream().allMatch(text -> text.matches("sha256=[0-9a-f]{64} .*")),
                    descriptions.toString());
        }
    }

    @Test
    void refusesAHomeThatAlreadyHasADatabase() throws Exception {
        Path reports = writeReports();
        Path home = Files.createDirectories(tempDir.resolve("live"));
        Files.writeString(home.resolve("chatmap.db"), "");

        IllegalArgumentException refused = assertThrows(IllegalArgumentException.class,
                () -> new ParallelLedgerRecordHarness().run(home, reports, "s", "r", 0));

        assertTrue(refused.getMessage().contains("already has a database"), refused.getMessage());
    }

    private Path writeReports() throws Exception {
        Path reports = Files.createDirectories(tempDir.resolve("reports"));
        for (String name : List.of("worker-1.md", "worker-2.md", "worker-3.md", "synthesis.md")) {
            Files.writeString(reports.resolve(name), "# " + name + "\nfindings\n");
        }
        return reports;
    }
}
