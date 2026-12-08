package chatmap.application.port.persistence;

import java.util.List;
import java.util.Map;

import chatmap.domain.LedgerEntry;
import chatmap.domain.LedgerRecordKey;

/** Read access to the hash-chained ledger journal and the rows it attests. */
public interface LedgerAuditStore {

    List<LedgerEntry> journal();

    Map<LedgerRecordKey, String> currentPayloads();
}
