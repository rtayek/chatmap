package chatmap.application.port.persistence;

/** Runs an application unit of work atomically. */
public interface TransactionManager {

    @FunctionalInterface
    interface Work<T> {
        T run();
    }

    <T> T inTransaction(Work<T> work);
}
