package chatmap.presentation.ui;

import chatmap.app.DefaultServiceIntegrations;
import chatmap.app.bootstrap.ChatMapPaths.ResolvedPaths;
import chatmap.app.ServiceGraph;
import chatmap.app.ServiceGraph.Integrations;
import chatmap.application.port.persistence.Persistence;

/** Builds a {@link ChatMapController} from the shared {@link ServiceGraph} wiring. */
public final class ChatMapControllerFactory {

    private ChatMapControllerFactory() {
    }

    public static ChatMapController create(Persistence persistence, ResolvedPaths paths) {
        return create(persistence, defaultIntegrations(), paths);
    }

    static ChatMapController create(Persistence persistence, Integrations integrations, ResolvedPaths paths) {
        return new ChatMapController(ServiceGraph.create(persistence, integrations, paths));
    }

    static Integrations defaultIntegrations() {
        return DefaultServiceIntegrations.create();
    }
}
