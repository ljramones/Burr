package org.dynamisengine.burrtoken.conformance;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;

/** Pinned Llama 3.1 conformance replay. Runs through the tokenizer supplied by the consumer. */
public final class ConformanceSuite {
    private ConformanceSuite() {}

    public interface Subject {
        int[] encode(String text, boolean addBos, boolean parseSpecial);
        String decode(int[] ids, boolean renderSpecial);
        byte[] tokenBytes(int id, boolean renderSpecial);
        int vocabularySize();
        boolean isEndOfGeneration(int id);
    }

    public record Result(int encodes, int decodes, int piecesPerMode) {}

    /** Throws on the first mismatch. The subject must already hold the qualified model definition. */
    public static Result verify(Subject subject) throws IOException {
        Map<String, String> cases = new HashMap<>();
        for (String line : lines("inputs.tsv")) {
            String[] f = line.split("\t", -1);
            cases.put(f[0], new String(HexFormat.of().parseHex(f[1]), StandardCharsets.UTF_8));
        }
        require(cases.size() == 665, "case count");
        List<String> expected = lines("expected.tsv");
        require(expected.size() == 2660, "expected row count");
        for (String row : expected) {
            String[] f = row.split("\t", -1);
            String options = f[0] + " BOS=" + f[1] + " parseSpecial=" + f[2];
            int[] ids = subject.encode(cases.get(f[0]), f[1].equals("1"), f[2].equals("1"));
            require(ids.length == Integer.parseInt(f[3]), "count for " + options);
            var digest = sha256();
            for (int id : ids) updateInt(digest, id);
            require(hex(digest).equals(f[4]), "ordered IDs for " + options);
            for (int mode = 0; mode <= 1; mode++) {
                digest.update(subject.decode(ids, mode == 1).getBytes(StandardCharsets.UTF_8));
                require(hex(digest).equals(f[5 + mode]), "decoded text mode " + mode + " for " + options);
            }
        }
        List<String> pieceHashes = lines("pieces.sha256");
        require(pieceHashes.size() == 2, "expected piece digests");
        int width = subject.vocabularySize();
        require(width == 128256, "vocabulary width");
        for (int mode = 0; mode <= 1; mode++) {
            var digest = sha256();
            for (int id = 0; id < width; id++) {
                byte[] piece = subject.tokenBytes(id, mode == 1);
                updateInt(digest, piece.length);
                digest.update(piece);
                if (mode == 0) {
                    boolean expectedEnd = id == 128001 || id == 128008 || id == 128009;
                    require(subject.isEndOfGeneration(id) == expectedEnd, "EOG flag for ID " + id);
                }
            }
            require(hex(digest).equals(pieceHashes.get(mode)), "vocabulary bytes for mode " + mode);
        }
        return new Result(expected.size(), 2 * expected.size(), width);
    }

    private static List<String> lines(String name) throws IOException {
        var stream = ConformanceSuite.class.getResourceAsStream("/burr-suite/" + name);
        if (stream == null) throw new IOException("Missing conformance resource " + name);
        try (var reader = new BufferedReader(new InputStreamReader(stream, StandardCharsets.US_ASCII))) {
            return reader.lines().toList();
        }
    }

    private static void updateInt(MessageDigest digest, int value) {
        for (int shift = 0; shift < 32; shift += 8) digest.update((byte) (value >>> shift));
    }

    private static String hex(MessageDigest digest) {
        return HexFormat.of().formatHex(digest.digest());
    }

    private static MessageDigest sha256() {
        try {
            return MessageDigest.getInstance("SHA-256");
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static void require(boolean ok, String context) {
        if (!ok) throw new AssertionError("Conformance mismatch: " + context);
    }
}
