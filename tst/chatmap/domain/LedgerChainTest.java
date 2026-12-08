package chatmap.domain;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;

import org.junit.jupiter.api.Test;

class LedgerChainTest {

    @Test
    void entryHashIsSha256OfTheExportedFieldsBeforeIt() throws Exception {
        LedgerEntry entry = LedgerEntry.linked(1, "2026-12-07T00:00:00Z", LedgerEntry.recorded,
                "workerAssignments", 7, LedgerEntry.insert, LedgerChain.genesisHash, "{\"id\":7}");

        String payload64 = Base64.getEncoder().encodeToString("{\"id\":7}".getBytes(StandardCharsets.UTF_8));
        String prefix = "1\t2026-12-07T00:00:00Z\trecorded\tworkerAssignments\t7\tinsert\t"
                + LedgerChain.genesisHash + "\t" + payload64;
        String expected = HexFormat.of().formatHex(
                MessageDigest.getInstance("SHA-256").digest(prefix.getBytes(StandardCharsets.UTF_8)));

        assertEquals(expected, entry.entryHash());
        assertEquals(prefix + "\t" + expected, entry.exportLine());
    }

    @Test
    void exportLineRoundTrips() {
        LedgerEntry entry = LedgerEntry.linked(1, "2026-12-07T00:00:00Z", LedgerEntry.backfilled,
                "workerSessions", 3, LedgerEntry.update, LedgerChain.genesisHash, "{\"note\":\"tab\\there é\"}");

        assertEquals(entry, LedgerEntry.parse(entry.exportLine()));
    }

    @Test
    void wellFormedChainHasNoProblems() {
        List<LedgerEntry> chain = chainOf(3);

        assertEquals(List.of(), LedgerChain.problems(chain));
        assertEquals(chain.get(2).entryHash(), LedgerChain.headHash(chain));
    }

    @Test
    void emptyChainHeadIsGenesis() {
        assertEquals(LedgerChain.genesisHash, LedgerChain.headHash(List.of()));
        assertEquals(List.of(), LedgerChain.problems(List.of()));
    }

    @Test
    void alteredPayloadIsDetected() {
        List<LedgerEntry> chain = chainOf(3);
        LedgerEntry original = chain.get(1);
        chain.set(1, new LedgerEntry(original.sequence(), original.recordedAt(), original.origin(),
                original.entity(), original.entityId(), original.operation(), original.previousHash(),
                "{\"id\":999}", original.entryHash()));

        List<String> problems = LedgerChain.problems(chain);

        assertEquals(1, problems.size());
        assertTrue(problems.get(0).contains("sequence 2"), problems.get(0));
        assertTrue(problems.get(0).contains("hash"), problems.get(0));
    }

    @Test
    void removedEntryIsDetected() {
        List<LedgerEntry> chain = chainOf(3);
        chain.remove(1);

        List<String> problems = LedgerChain.problems(chain);

        assertTrue(problems.stream().anyMatch(problem -> problem.contains("sequence")), problems.toString());
        assertTrue(problems.stream().anyMatch(problem -> problem.contains("previous")), problems.toString());
    }

    @Test
    void rehashedForgeryStillBreaksTheNextLink() {
        List<LedgerEntry> chain = chainOf(3);
        LedgerEntry original = chain.get(1);
        chain.set(1, LedgerEntry.linked(original.sequence(), original.recordedAt(), original.origin(),
                original.entity(), original.entityId(), original.operation(), original.previousHash(),
                "{\"id\":999}"));

        List<String> problems = LedgerChain.problems(chain);

        assertEquals(1, problems.size());
        assertTrue(problems.get(0).contains("sequence 3"), problems.get(0));
    }

    private static List<LedgerEntry> chainOf(int size) {
        List<LedgerEntry> chain = new ArrayList<>();
        String previous = LedgerChain.genesisHash;
        for (int sequence = 1; sequence <= size; sequence++) {
            LedgerEntry entry = LedgerEntry.linked(sequence, "2026-12-07T00:00:0" + sequence + "Z",
                    LedgerEntry.recorded, "workerLifecycleEvents", sequence, LedgerEntry.insert, previous,
                    "{\"id\":" + sequence + "}");
            chain.add(entry);
            previous = entry.entryHash();
        }
        return chain;
    }
}
