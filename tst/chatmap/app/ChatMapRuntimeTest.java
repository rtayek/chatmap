package chatmap.app;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.slf4j.Logger;

import chatmap.app.bootstrap.LoggingBootstrap;
import chatmap.application.port.persistence.StorageException;
import chatmap.domain.SearchResult;

final class ChatMapRuntimeTest {

    @TempDir
    Path tempDir;

    private String originalLogDirectory;

    @BeforeEach
    void rememberLogDirectoryProperty() {
        originalLogDirectory = System.getProperty(LoggingBootstrap.LOG_DIRECTORY_PROPERTY);
    }

    @AfterEach
    void releaseLogFileAndRestoreProperty() {
        LoggingBootstrap.initializeTemporaryFallback();
        restoreLogDirectoryProperty(originalLogDirectory);
    }

    @Test
    void opensExplicitHomeInitializesDatabaseAndServices() throws Exception {
        Path home = tempDir.resolve("runtime-home");

        try (ChatMapRuntime runtime = ChatMapRuntime.open(List.of("--home", home.toString()))) {
            assertEquals(home.toAbsolutePath().normalize(), runtime.paths().homeDirectory());
            assertTrue(Files.isDirectory(home));
            assertTrue(Files.isDirectory(home.resolve("logs")));
            assertTrue(Files.isRegularFile(home.resolve("chatmap.db")));
            assertTrue(allChats(runtime).isEmpty());
        }
    }

    @Test
    void closeClosesTheDatabaseConnection() throws Exception {
        Path home = tempDir.resolve("close-home");
        ChatMapRuntime runtime = ChatMapRuntime.open(List.of("--home", home.toString()));
        runtime.close();

        StorageException closed = assertThrows(StorageException.class,
                () -> allChats(runtime));
        assertTrue(closed.getMessage().toLowerCase(java.util.Locale.ROOT).contains("closed"));
    }

    @Test
    void backendLaneWorkDoesNotBlockDbLaneWork() throws Exception {
        Path home = tempDir.resolve("lanes-home");
        try (ChatMapRuntime runtime = ChatMapRuntime.open(List.of("--home", home.toString()))) {
            CountDownLatch backendTaskStarted = new CountDownLatch(1);
            CountDownLatch releaseBackendTask = new CountDownLatch(1);

            runtime.submitBackendWork(() -> {
                backendTaskStarted.countDown();
                try {
                    releaseBackendTask.await(2, TimeUnit.SECONDS);
                } catch (InterruptedException ignored) {
                    Thread.currentThread().interrupt();
                }
            });
            assertTrue(backendTaskStarted.await(1, TimeUnit.SECONDS));

            // Submitted while the backend lane is still blocked; must not queue behind it.
            assertTrue(runtime.submit(() -> allChats(runtime)).get(1, TimeUnit.SECONDS).isEmpty());

            releaseBackendTask.countDown();
        }
    }

    @Test
    void rejectsUnexpectedArgumentsWithoutCreatingHome() {
        Path home = tempDir.resolve("bad-home");

        assertThrows(IllegalArgumentException.class,
                () -> ChatMapRuntime.open(List.of("--home", home.toString(), "extra")));

        assertFalse(Files.exists(home));
    }

    @Test
    void runtimeHasNoStaticApplicationLogger() {
        boolean hasStaticLogger = List.of(ChatMapRuntime.class.getDeclaredFields()).stream()
                .anyMatch(field -> Modifier.isStatic(field.getModifiers())
                        && Logger.class.isAssignableFrom(field.getType()));

        assertFalse(hasStaticLogger);
    }

    private static List<SearchResult> allChats(ChatMapRuntime runtime) {
        return runtime.services().searchService().searchResults("");
    }

    private static void restoreLogDirectoryProperty(String value) {
        if (value == null) {
            System.clearProperty(LoggingBootstrap.LOG_DIRECTORY_PROPERTY);
        } else {
            System.setProperty(LoggingBootstrap.LOG_DIRECTORY_PROPERTY, value);
        }
    }
}
