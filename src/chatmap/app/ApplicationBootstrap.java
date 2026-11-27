package chatmap.app;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import chatmap.application.port.persistence.Persistence;
import chatmap.app.bootstrap.ChatMapPaths.ResolvedPaths;
import chatmap.app.bootstrap.LoggingBootstrap;
import chatmap.infrastructure.persistence.sqlite.SqlitePersistence;

/** Opens the configured database and composes application services. */
public final class ApplicationBootstrap {

    private ApplicationBootstrap() {
    }

    public static ServiceGraph open(ResolvedPaths paths, ServiceGraph.Integrations integrations)
            throws IOException {
        LoggingBootstrap.initialize(paths);
        Files.createDirectories(paths.homeDirectory());
        SqlitePersistence persistence = SqlitePersistence.openInitialized("jdbc:sqlite:" + paths.databasePath());
        try {
            return ServiceGraph.create(persistence, integrations, paths);
        } catch (RuntimeException failure) {
            try {
                persistence.close();
            } catch (RuntimeException closeFailure) {
                failure.addSuppressed(closeFailure);
            }
            throw failure;
        }
    }

    static Persistence openReadOnly(Path databasePath) {
        return SqlitePersistence.openReadOnly(databasePath);
    }
}
