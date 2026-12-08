package chatmap.infrastructure.persistence.sqlite;

import java.io.IOException;
import java.sql.Connection;
import java.sql.SQLException;
import java.nio.file.Path;
import java.util.Objects;

import chatmap.application.port.persistence.ChatStore;
import chatmap.application.port.persistence.LedgerAuditStore;
import chatmap.application.port.persistence.MessageStore;
import chatmap.application.port.persistence.Persistence;
import chatmap.application.port.persistence.ProjectStore;
import chatmap.application.port.persistence.PromptRouteStore;
import chatmap.application.port.persistence.RelatedProjectStore;
import chatmap.application.port.persistence.SearchStore;
import chatmap.application.port.persistence.SummaryStore;
import chatmap.application.port.persistence.TagStore;
import chatmap.application.port.persistence.TransactionManager;
import chatmap.application.port.persistence.WorkerLifecycleStore;

/** SQLite-backed storage ports sharing one owned connection. */
public final class SqlitePersistence implements Persistence {

    public static SqlitePersistence openInitialized(String jdbcUrl) throws IOException {
        try {
            return new SqlitePersistence(new Database(jdbcUrl).openAndInitialize());
        } catch (SQLException failure) {
            throw SqliteStorage.translate(failure);
        }
    }

    public static SqlitePersistence openReadOnly(Path databasePath) {
        try {
            return new SqlitePersistence(ReadOnlyDatabase.open(databasePath));
        } catch (SQLException failure) {
            throw SqliteStorage.translate(failure);
        }
    }

    public SqlitePersistence(Connection connection) {
        this.connection = Objects.requireNonNull(connection, "connection");
        transactions = new TransactionRunner(connection);
        chats = new ChatRepository(connection);
        messages = new MessageRepository(connection);
        projects = new ProjectRepository(connection);
        relatedProjects = new RelatedProjectRepository(connection);
        promptRoutes = new PromptRouteRepository(connection);
        workerLifecycle = new WorkerLifecycleRepository(connection);
        ledgerAudit = new LedgerAuditRepository(connection);
        tags = new TagRepository(connection);
        summaries = new SummaryRepository(connection);
        search = new SearchRepository(connection);
    }

    @Override
    public ChatStore chats() {
        return chats;
    }

    @Override
    public MessageStore messages() {
        return messages;
    }

    @Override
    public ProjectStore projects() {
        return projects;
    }

    @Override
    public RelatedProjectStore relatedProjects() {
        return relatedProjects;
    }

    @Override
    public PromptRouteStore promptRoutes() {
        return promptRoutes;
    }

    @Override
    public WorkerLifecycleStore workerLifecycle() {
        return workerLifecycle;
    }

    @Override
    public LedgerAuditStore ledgerAudit() {
        return ledgerAudit;
    }

    @Override
    public TagStore tags() {
        return tags;
    }

    @Override
    public SummaryStore summaries() {
        return summaries;
    }

    @Override
    public SearchStore search() {
        return search;
    }

    @Override
    public TransactionManager transactions() {
        return transactions;
    }

    @Override
    public void close() {
        try {
            connection.close();
        } catch (SQLException failure) {
            throw SqliteStorage.translate(failure);
        }
    }

    private final Connection connection;
    private final TransactionManager transactions;
    private final ChatStore chats;
    private final MessageStore messages;
    private final ProjectStore projects;
    private final RelatedProjectStore relatedProjects;
    private final PromptRouteStore promptRoutes;
    private final WorkerLifecycleStore workerLifecycle;
    private final LedgerAuditStore ledgerAudit;
    private final TagStore tags;
    private final SummaryStore summaries;
    private final SearchStore search;
}
