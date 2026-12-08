package chatmap.application.service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import chatmap.application.port.persistence.LedgerAuditStore;
import chatmap.domain.LedgerChain;
import chatmap.domain.LedgerEntry;
import chatmap.domain.LedgerRecordKey;
import chatmap.domain.LedgerVerification;

/** Verifies the worker-lifecycle ledger and exports it for standalone checking. */
public final class LedgerAuditService {

    public static final String exportHeader = "# chatmap ledger export v1";

    public LedgerAuditService(LedgerAuditStore store) {
        this.store = Objects.requireNonNull(store, "store");
    }

    public LedgerVerification verify() {
        List<LedgerEntry> journal = store.journal();
        List<String> problems = new ArrayList<>(LedgerChain.problems(journal));
        Map<LedgerRecordKey, String> journaled = latestPayloads(journal);
        Map<LedgerRecordKey, String> current = store.currentPayloads();
        current.forEach((key, payload) -> {
            String attested = journaled.get(key);
            if (attested == null) {
                problems.add(key + ": row is not in the journal");
            } else if (!attested.equals(payload)) {
                problems.add(key + ": row differs from its latest journal entry");
            }
        });
        journaled.keySet().stream()
                .filter(key -> !current.containsKey(key))
                .forEach(key -> problems.add(key + ": journaled row is missing"));
        int backfilled = (int) journal.stream()
                .filter(entry -> entry.origin().equals(LedgerEntry.backfilled))
                .count();
        return new LedgerVerification(journal.size(), backfilled, LedgerChain.headHash(journal), problems);
    }

    public String export() {
        StringBuilder export = new StringBuilder(exportHeader).append('\n');
        for (LedgerEntry entry : store.journal()) {
            export.append(entry.exportLine()).append('\n');
        }
        return export.toString();
    }

    private static Map<LedgerRecordKey, String> latestPayloads(List<LedgerEntry> journal) {
        Map<LedgerRecordKey, String> latest = new LinkedHashMap<>();
        for (LedgerEntry entry : journal) {
            latest.put(new LedgerRecordKey(entry.entity(), entry.entityId()), entry.payload());
        }
        return latest;
    }

    private final LedgerAuditStore store;
}
