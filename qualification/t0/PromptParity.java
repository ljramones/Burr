package org.dynamisengine.nn.inference.llama31metal;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HexFormat;

/** Reproduce Step 10/12 fixture construction using the released EI tokenizer on CPU. */
public final class PromptParity {
    private static int[] ledger(Path path, int count) throws Exception {
        var lines = Files.readAllLines(path);
        if (lines.size() != count + 1 || !lines.getFirst().equals("position,input_token")) {
            throw new IllegalArgumentException("Invalid ledger " + path.getFileName());
        }
        int[] result = new int[count];
        for (int i = 0; i < count; i++) {
            String[] row = lines.get(i + 1).split(",", -1);
            if (row.length != 2 || Integer.parseInt(row[0]) != i) {
                throw new IllegalArgumentException("Invalid ledger position " + i);
            }
            result[i] = Integer.parseInt(row[1]);
        }
        return result;
    }

    private static void compare(int[] expected, int[] actual, String name) {
        int index = Arrays.mismatch(expected, actual);
        if (index >= 0) throw new AssertionError(name + " first mismatch at position " + index);
    }

    public static void main(String[] args) throws Exception {
        Path dir = Path.of(args[1]);
        try (var gguf = Gguf.open(Path.of(args[0]))) {
            var tokenizer = LlamaTokenizer.from(gguf);
            String shortText = Files.readString(dir.resolve("short.txt"));
            String extraText = Files.readString(dir.resolve("extra.txt"));
            int[] shortIds = tokenizer.encode(shortText, true, false);
            int[] extraIds = tokenizer.encode(extraText, true, false);
            if (shortIds.length < 4224 || extraIds.length < 28673
                    || shortIds[0] != 128000 || extraIds[0] != 128000) {
                throw new AssertionError("Invalid source length or BOS");
            }
            compare(ledger(dir.resolve("tokens-4k.csv"), 4224), Arrays.copyOf(shortIds, 4224), "4K");
            int[] assembled = Arrays.copyOf(extraIds, 32896);
            System.arraycopy(shortIds, 1, assembled, 28673, 4223);
            compare(ledger(dir.resolve("tokens-32k.csv"), 32896), assembled, "32K");
            System.out.println("4K: all 4224 IDs match; 32K: all 32896 IDs match");
            String digest = HexFormat.of().formatHex(gguf.tokenizerSha256());
            if (!digest.equals("e7d3803fd25fa8be6864f6407213a6769df77c3811dca9731b57ee2efb0104e5")) {
                throw new AssertionError("EI tokenizer.sha256 drift: " + digest);
            }
            System.out.println("EI tokenizer.sha256=" + digest);
        }
    }
}
