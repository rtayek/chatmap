package chatmap.application.port.persistence;

/** Reports that a stored value conflicts with an existing unique value. */
public final class StorageConflictException extends StorageException {

    public StorageConflictException(String message, Throwable cause) {
        super(message, cause);
    }
}
