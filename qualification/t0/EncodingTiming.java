package org.dynamisengine.nn.inference.llama31metal;

import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;

/** One qualified CPU encoding per fresh process. The host scheduler owns the timing window. */
public final class EncodingTiming {
    private static String verifiedPrefix(LlamaTokenizer tokenizer, byte[] original, int[] expected) throws Exception {
        int end = 0;
        if (expected[0] != tokenizer.bosTokenId()) throw new AssertionError("Missing initial BOS");
        for (int i = 1; i < expected.length; i++) {
            byte[] piece = tokenizer.tokenBytes(expected[i], false);
            if (piece.length > original.length - end
                    || !Arrays.equals(original, end, end + piece.length, piece, 0, piece.length)) {
                throw new AssertionError("Token bytes differ from original source at ID " + i);
            }
            end += piece.length;
        }
        // Slice the original source bytes and require a complete UTF-8 boundary and exact re-encoding.
        String text = StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(original, 0, end)).toString();
        check(expected, tokenizer.encode(text, true, false));
        return text;
    }

    private static void check(int[] expected, int[] actual) {
        int index = Arrays.mismatch(expected, actual);
        if (index >= 0) throw new AssertionError("Timing workload mismatch at ID " + index);
    }

    private static int[] ledger(Path dir, String name, int depth) throws Exception {
        var lines = Files.readAllLines(dir.resolve(name));
        int[] ids = new int[depth];
        for (int i = 0; i < depth; i++) {
            var row = lines.get(i + 1).split(",");
            if (Integer.parseInt(row[0]) != i) throw new AssertionError("Ledger position " + i);
            ids[i] = Integer.parseInt(row[1]);
        }
        return ids;
    }

    private static int[] encode(LlamaTokenizer tokenizer, String shortText, String extraText) {
        if (extraText == null) return tokenizer.encode(shortText, true, false);
        int[] first = tokenizer.encode(extraText, true, false);
        int[] second = tokenizer.encode(shortText, true, false);
        int[] ordered = Arrays.copyOf(first, first.length + second.length - 1);
        System.arraycopy(second, 1, ordered, first.length, second.length - 1);
        return ordered;
    }

    public static void main(String[] args) throws Exception {
        var tokenizer = LlamaTokenizer.load(Path.of(args[1]));
        Path dir = Path.of(args[2]);
        if (args[0].equals("prepare")) {
            int[] shortIds = ledger(dir, "tokens-4k.csv", 4096);
            int[] longIds = ledger(dir, "tokens-32k.csv", 32768);
            String shortText = verifiedPrefix(tokenizer, Files.readAllBytes(dir.resolve("short.txt")), shortIds);
            String extraText = verifiedPrefix(tokenizer, Files.readAllBytes(dir.resolve("extra.txt")), Arrays.copyOf(longIds, 28673));
            check(longIds, encode(tokenizer, shortText, extraText));
            Files.writeString(dir.resolve("short-prefix.txt"), shortText);
            Files.writeString(dir.resolve("extra-prefix.txt"), extraText);
            System.out.println("Verified exact 4096 and 32768 ID timing workloads from original source bytes");
            return;
        }

        int depth = Integer.parseInt(args[0]);
        if (depth != 4096 && depth != 32768) throw new IllegalArgumentException("Expected depth 4096 or 32768");
        int[] expected = ledger(dir, depth == 4096 ? "tokens-4k.csv" : "tokens-32k.csv", depth);
        String shortText = Files.readString(dir.resolve("short-prefix.txt"));
        String extraText = depth == 32768 ? Files.readString(dir.resolve("extra-prefix.txt")) : null;
        long start = System.nanoTime();
        int[] actual = encode(tokenizer, shortText, extraText);
        long elapsed = System.nanoTime() - start;
        check(expected, actual);
        System.out.printf("{\"depth\":%d,\"encode_ns\":%d,\"identical_ids\":%d}%n", depth, elapsed, actual.length);
    }
}
