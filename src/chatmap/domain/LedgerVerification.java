package chatmap.domain;

import java.util.List;

/** Outcome of checking the ledger journal's chain and the rows it attests. */
public record LedgerVerification(int entries, int backfilledEntries, String headHash, List<String> problems) {

    public LedgerVerification {
        problems = List.copyOf(problems);
    }

    public boolean passed() {
        return problems.isEmpty();
    }
}
