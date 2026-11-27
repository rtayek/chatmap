package chatmap.app;

import java.nio.file.Files;
import java.nio.file.Path;

import chatmap.application.port.persistence.Persistence;
import chatmap.application.port.persistence.StorageException;
import chatmap.application.service.ExportService;
import chatmap.application.service.MemoryReadService;
import chatmap.application.service.SearchService;
import chatmap.infrastructure.document.FilesystemProjectDocumentReader;
import chatmap.infrastructure.exporter.HandoffExporter;
import chatmap.infrastructure.exporter.MarkdownExporter;
import chatmap.infrastructure.persistence.sqlite.SqlitePersistence;

/** Minimal read-only composition root for the MCP adapter. */
public final class ReadOnlyMcpRuntime implements AutoCloseable {

    private ReadOnlyMcpRuntime(Persistence persistence, MemoryReadService memoryReads) {
        this.persistence = persistence;
        this.memoryReads = memoryReads;
    }

    public static ReadOnlyMcpRuntime open(Path home, long projectId, Path projectRoot) {
        Path normalizedHome = home.toAbsolutePath().normalize();
        if (!Files.isDirectory(normalizedHome)) {
            throw new StorageException("Read-only ChatMap home does not exist: " + normalizedHome);
        }
        Path databasePath = normalizedHome.resolve("chatmap.db");
        Persistence persistence = SqlitePersistence.openReadOnly(databasePath);
        try {
            var chats = persistence.chats();
            var messages = persistence.messages();
            var projects = persistence.projects();
            if (projects.findById(projectId).isEmpty()) {
                throw new StorageException("Configured project does not exist: " + projectId);
            }
            ExportService exportService = new ExportService(chats, messages, projects, persistence.tags(),
                    new MarkdownExporter(), new HandoffExporter());
            SearchService searchService = new SearchService(persistence.search());
            MemoryReadService memoryReads = new MemoryReadService(searchService, exportService,
                    new FilesystemProjectDocumentReader(projectRoot), projectId);
            return new ReadOnlyMcpRuntime(persistence, memoryReads);
        } catch (RuntimeException | Error failure) {
            try {
                persistence.close();
            } catch (RuntimeException closeFailure) {
                failure.addSuppressed(closeFailure);
            }
            throw failure;
        }
    }

    public MemoryReadService memoryReads() {
        return memoryReads;
    }

    @Override
    public void close() {
        persistence.close();
    }

    private final Persistence persistence;
    private final MemoryReadService memoryReads;
}
