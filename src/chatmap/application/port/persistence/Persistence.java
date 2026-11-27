package chatmap.application.port.persistence;

/** Owns one configured set of storage ports and its lifecycle. */
public interface Persistence extends AutoCloseable {

    ChatStore chats();

    MessageStore messages();

    ProjectStore projects();

    RelatedProjectStore relatedProjects();

    PromptRouteStore promptRoutes();

    WorkerLifecycleStore workerLifecycle();

    TagStore tags();

    SummaryStore summaries();

    SearchStore search();

    TransactionManager transactions();

    @Override
    void close();
}
