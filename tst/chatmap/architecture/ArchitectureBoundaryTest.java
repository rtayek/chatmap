package chatmap.architecture;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import org.junit.jupiter.api.Test;

/**
 * Source-level checks that the Checkstyle ImportControl rules
 * ({@code config/checkstyle/import-control.xml}) do not express.
 */
class ArchitectureBoundaryTest {

    private static final Path SOURCE_ROOT = Path.of("src");

    @Test
    void productionPackagesDoNotDependOnA2aExperiment() throws IOException {
        for (SourceFile source : allSources()) {
            if (source.packageName().equals("chatmap.a2a.experiment")
                    || source.packageName().startsWith("chatmap.a2a.experiment.")) {
                continue;
            }
            assertFalse(source.text().contains("import chatmap.a2a.experiment."),
                    () -> source.path() + " makes production code depend on the A2A experiment");
        }
    }

    @Test
    void javafxIsConfinedToUiAndCompositionPackages() throws IOException {
        for (SourceFile source : allSources()) {
            if (!source.text().contains("import javafx.")) {
                continue;
            }
            assertTrue(source.packageName().startsWith("chatmap.presentation.ui")
                            || source.packageName().startsWith("chatmap.app"),
                    () -> source.path() + " introduces JavaFX outside presentation or composition");
        }
    }

    @Test
    void cliExecutionDoesNotRestoreLegacyStandardBackend() {
        assertFalse(Files.exists(SOURCE_ROOT.resolve("chatmap/infrastructure/llm/StandardCliBackend.java")),
                "StandardCliBackend is a removed legacy LlmBackend path; use provider-specific CliLlmProvider subclasses");
    }

    @Test
    void llmResponseCannotDefaultToFalseClaudeMetadata() throws IOException {
        Path source = SOURCE_ROOT.resolve("chatmap/application/port/llm/LlmResponse.java");
        String text = Files.readString(source);

        assertFalse(text.contains("Channel.claudeCli, backendId.value(), \"default\""),
                "LlmResponse must not silently label responses as Claude/default");
    }

    private static List<SourceFile> allSources() throws IOException {
        try (var paths = Files.walk(SOURCE_ROOT)) {
            return paths.filter(path -> path.toString().endsWith(".java"))
                    .map(ArchitectureBoundaryTest::read)
                    .toList();
        }
    }

    private static SourceFile read(Path path) {
        try {
            String text = Files.readString(path);
            String packageName = text.lines()
                    .filter(line -> line.startsWith("package "))
                    .map(line -> line.substring("package ".length(), line.indexOf(';')).trim())
                    .findFirst()
                    .orElse("");
            return new SourceFile(path, packageName, text);
        } catch (IOException failure) {
            throw new IllegalStateException("Could not read " + path, failure);
        }
    }

    private record SourceFile(Path path, String packageName, String text) {
    }
}
