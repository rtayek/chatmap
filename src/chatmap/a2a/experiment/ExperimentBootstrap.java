package chatmap.a2a.experiment;

import java.io.IOException;

import chatmap.app.ApplicationBootstrap;
import chatmap.app.ServiceGraph;
import chatmap.app.bootstrap.ChatMapPaths.ParsedArguments;
import chatmap.app.bootstrap.ChatMapPaths.ResolvedPaths;
import chatmap.app.bootstrap.LoggingBootstrap;

/**
 * Opens an isolated ChatMap {@link ServiceGraph} for the A2A experiment using only the
 * {@code chatmap.app} composition root, so the experiment never depends on presentation.
 */
final class ExperimentBootstrap {

    private ExperimentBootstrap() {
    }

    static ExperimentContext openHome(String home) throws IOException {
        ParsedArguments parsed = LoggingBootstrap.bootstrap(new String[] {"--home", home});
        ResolvedPaths paths = parsed.paths();
        return new ExperimentContext(
                ApplicationBootstrap.open(paths, ServiceGraph.Integrations.none()), paths);
    }

    record ExperimentContext(ServiceGraph services, ResolvedPaths paths) implements AutoCloseable {

        @Override
        public void close() {
            services.close();
        }
    }
}
