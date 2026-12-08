package chatmap.domain;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Objects;

/**
 * One append-only, hash-linked record of a worker-lifecycle write.
 *
 * <p>The export line is tab-separated: sequence, recordedAt, origin, entity, entityId,
 * operation, previousHash, Base64 payload, entryHash. The entry hash is the lowercase
 * hex SHA-256 of the UTF-8 bytes of the first eight fields joined by tabs, so a third
 * party can recompute it with standard tools.
 */
public record LedgerEntry(
        long sequence,
        String recordedAt,
        String origin,
        String entity,
        long entityId,
        String operation,
        String previousHash,
        String payload,
        String entryHash) {

    public static final String recorded = "recorded";
    public static final String backfilled = "backfilled";
    public static final String insert = "insert";
    public static final String update = "update";

    public LedgerEntry {
        requireField(recordedAt, "recordedAt");
        requireField(origin, "origin");
        requireField(entity, "entity");
        requireField(operation, "operation");
        requireField(previousHash, "previousHash");
        Objects.requireNonNull(payload, "payload");
        requireField(entryHash, "entryHash");
    }

    public static LedgerEntry linked(long sequence, String recordedAt, String origin, String entity, long entityId,
            String operation, String previousHash, String payload) {
        String hashInput = hashInput(sequence, recordedAt, origin, entity, entityId, operation, previousHash, payload);
        return new LedgerEntry(sequence, recordedAt, origin, entity, entityId, operation, previousHash, payload,
                sha256(hashInput));
    }

    public static LedgerEntry parse(String exportLine) {
        String[] fields = exportLine.split("\t", -1);
        if (fields.length != 9) {
            throw new IllegalArgumentException("Ledger export line must have 9 tab-separated fields, found "
                    + fields.length);
        }
        return new LedgerEntry(Long.parseLong(fields[0]), fields[1], fields[2], fields[3], Long.parseLong(fields[4]),
                fields[5], fields[6], new String(Base64.getDecoder().decode(fields[7]), StandardCharsets.UTF_8),
                fields[8]);
    }

    public boolean hashMatches() {
        return sha256(hashInput(sequence, recordedAt, origin, entity, entityId, operation, previousHash, payload))
                .equals(entryHash);
    }

    public String exportLine() {
        return hashInput(sequence, recordedAt, origin, entity, entityId, operation, previousHash, payload)
                + "\t" + entryHash;
    }

    private static String hashInput(long sequence, String recordedAt, String origin, String entity, long entityId,
            String operation, String previousHash, String payload) {
        return String.join("\t", Long.toString(sequence), recordedAt, origin, entity, Long.toString(entityId),
                operation, previousHash,
                Base64.getEncoder().encodeToString(payload.getBytes(StandardCharsets.UTF_8)));
    }

    private static String sha256(String text) {
        try {
            return HexFormat.of().formatHex(
                    MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException("SHA-256 is required of every Java platform", impossible);
        }
    }

    private static void requireField(String value, String name) {
        Objects.requireNonNull(value, name);
        if (value.isEmpty() || value.indexOf('\t') >= 0 || value.indexOf('\n') >= 0 || value.indexOf('\r') >= 0) {
            throw new IllegalArgumentException(name + " must be nonempty and free of tabs and line breaks");
        }
    }
}
