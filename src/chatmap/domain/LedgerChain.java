package chatmap.domain;

import java.util.ArrayList;
import java.util.List;

/** Verifies the links of a ledger journal in sequence order. */
public final class LedgerChain {

    public static final String genesisHash = "0".repeat(64);

    private LedgerChain() {
    }

    public static List<String> problems(List<LedgerEntry> entries) {
        List<String> problems = new ArrayList<>();
        String expectedPrevious = genesisHash;
        long expectedSequence = 1;
        for (LedgerEntry entry : entries) {
            if (entry.sequence() != expectedSequence) {
                problems.add("sequence " + entry.sequence() + ": expected sequence " + expectedSequence);
            }
            if (!entry.previousHash().equals(expectedPrevious)) {
                problems.add("sequence " + entry.sequence() + ": previous hash does not match the prior entry");
            }
            if (!entry.hashMatches()) {
                problems.add("sequence " + entry.sequence() + ": entry hash does not match its content");
            }
            expectedPrevious = entry.entryHash();
            expectedSequence = entry.sequence() + 1;
        }
        return problems;
    }

    public static String headHash(List<LedgerEntry> entries) {
        return entries.isEmpty() ? genesisHash : entries.get(entries.size() - 1).entryHash();
    }
}
