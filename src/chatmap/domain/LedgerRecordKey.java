package chatmap.domain;

import java.util.Objects;

/** Identifies one worker-lifecycle row by its table and id. */
public record LedgerRecordKey(String entity, long entityId) {

    public LedgerRecordKey {
        Objects.requireNonNull(entity, "entity");
    }

    @Override
    public String toString() {
        return entity + "/" + entityId;
    }
}
