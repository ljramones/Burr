import org.dynamisengine.burrtoken.EncodeOptions;
import org.dynamisengine.burrtoken.Tokenizer;
import org.dynamisengine.burrtoken.TokenizerDefinition;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.Executors;

/** Conformance client. Only the Burr jar and this class are on its classpath. */
public final class ScalarParity {
    private record Input(String[] tokens, int[] types, String[] merges, int bos, int eos) {
        TokenizerDefinition definition(Map<String, Boolean> flags) {
            return new TokenizerDefinition("gpt2", "llama-bpe", flags, tokens, types, merges, bos, eos);
        }

        static Input read(Path path) throws Exception {
            try (var in = input(path)) {
                int bos = in.readInt();
                int eos = in.readInt();
                String[] tokens = new String[in.readInt()];
                int[] types = new int[tokens.length];
                for (int i = 0; i < tokens.length; i++) {
                    tokens[i] = readText(in);
                    types[i] = in.readInt();
                }
                String[] merges = new String[in.readInt()];
                for (int i = 0; i < merges.length; i++) merges[i] = readText(in);
                return new Input(tokens, types, merges, bos, eos);
            }
        }
    }

    private static DataInputStream input(Path path) throws Exception {
        return new DataInputStream(new BufferedInputStream(Files.newInputStream(path)));
    }

    private static String readText(DataInputStream in) throws Exception {
        return new String(in.readNBytes(in.readInt()), StandardCharsets.UTF_8);
    }

    private static void check(boolean ok, String label) {
        if (!ok) throw new AssertionError(label);
    }

    private static void compare(int[] expected, int[] actual, String label) {
        int index = Arrays.mismatch(expected, actual);
        if (index >= 0) throw new AssertionError(label + " first differing ID at " + index);
    }

    private static void expectMismatch(int[] expected, int[] actual, int index, String name) {
        try {
            compare(expected, actual, name);
        } catch (AssertionError failure) {
            check(failure.getMessage().equals(name + " first differing ID at " + index), name + " failed at wrong position");
            return;
        }
        throw new AssertionError("Negative control passed: " + name);
    }

    private static void comparePiece(int id, byte[] expected, byte[] actual) {
        int index = Arrays.mismatch(expected, actual);
        if (index >= 0) throw new AssertionError("piece " + id + " first differing byte at " + index);
    }

    private static int checkOracle(Tokenizer tokenizer, Path dir) throws Exception {
        int chunkings = 0;
        var hex = HexFormat.of();
        var rows = Files.readAllLines(dir.resolve("oracle.tsv"));
        check(rows.size() == 2661, "required oracle row count");
        for (String row : rows.subList(1, rows.size())) {
            String[] f = row.split("\t", -1);
            String text = new String(hex.parseHex(f[3]), StandardCharsets.UTF_8);
            int[] ids = tokenizer.encode(text, new EncodeOptions(f[1].equals("1"), f[2].equals("1")));
            int[] expected = f[4].isEmpty() ? new int[0] : Arrays.stream(f[4].split(",")).mapToInt(Integer::parseInt).toArray();
            compare(expected, ids, f[0] + "/bos=" + f[1] + "/special=" + f[2]);
            for (int mode = 0; mode < 2; mode++) {
                String decoded = tokenizer.decode(ids, mode == 1);
                String nativeText = new String(hex.parseHex(f[5 + mode]), StandardCharsets.UTF_8);
                check(decoded.equals(nativeText), "decode " + f[0]);
                chunkings += checkChunks(tokenizer, ids, nativeText, mode == 1, f[0]);
            }
        }
        var eog = new HashSet<Integer>();
        for (int mode = 0; mode < 2; mode++) {
            try (var pieces = input(dir.resolve("pieces" + mode + ".bin"))) {
                for (int id = 0; id < tokenizer.vocabularySize(); id++) {
                    int n = Integer.reverseBytes(pieces.readInt());
                    byte[] expected = pieces.readNBytes(n);
                    check(expected.length == n, "truncated native piece " + id);
                    comparePiece(id, expected, tokenizer.tokenBytes(id, mode == 1));
                    if (tokenizer.isEndOfGeneration(id)) eog.add(id);
                }
                check(pieces.read() == -1, "piece file length");
            }
        }
        check(eog.equals(Set.of(128001, 128008, 128009)), "EOG set");
        return chunkings;
    }

    private static int checkChunks(Tokenizer tokenizer, int[] ids, String expected, boolean render, String label) {
        int comparisons = 0;
        if (ids.length <= 16) {
            for (int split = 0; split <= ids.length; split++) {
                var decoder = tokenizer.newDecoder(render);
                String result = decoder.accept(Arrays.copyOf(ids, split))
                        + decoder.accept(Arrays.copyOfRange(ids, split, ids.length)) + decoder.finish();
                check(result.equals(expected), "stream split " + split + " in " + label);
                comparisons++;
            }
        }
        var random = new java.util.Random(90112L + label.hashCode());
        for (int trial = 0; trial < 3; trial++) {
            var decoder = tokenizer.newDecoder(render);
            var output = new StringBuilder();
            for (int i = 0; i < ids.length;) {
                int next = Math.min(ids.length, i + (trial == 0 ? 1 : 1 + random.nextInt(12)));
                output.append(decoder.accept(Arrays.copyOfRange(ids, i, next)));
                i = next;
            }
            output.append(decoder.finish());
            check(expected.contentEquals(output), "stream chunks in " + label);
            comparisons++;
        }
        return comparisons;
    }

    private static void checkPrompts(Tokenizer tokenizer, Path dir) throws Exception {
        int[] shortIds = tokenizer.encode(Files.readString(dir.resolve("short.txt")), EncodeOptions.RAW);
        int[] extraIds = tokenizer.encode(Files.readString(dir.resolve("extra.txt")), EncodeOptions.RAW);
        check(shortIds.length >= 4224 && extraIds.length >= 28673, "source lengths");
        int[] assembled = Arrays.copyOf(extraIds, 32896);
        System.arraycopy(shortIds, 1, assembled, 28673, 4223);
        compareLedger(dir.resolve("tokens-4k.csv"), Arrays.copyOf(shortIds, 4224));
        compareLedger(dir.resolve("tokens-32k.csv"), assembled);
    }

    private static void compareLedger(Path path, int[] ids) throws Exception {
        var lines = Files.readAllLines(path);
        check(ids.length == lines.size() - 1, "ledger length");
        for (int i = 0; i < ids.length; i++) {
            check(lines.get(i + 1).equals(i + "," + ids[i]), path.getFileName() + " position " + i);
        }
    }

    static TokenizerDefinition readDefinition(Path dir) throws Exception {
        return Input.read(dir.resolve("definition.bin")).definition(Map.of());
    }

    public static void main(String[] args) throws Exception {
        Path dir = Path.of(args[0]);
        Input data = Input.read(dir.resolve("definition.bin"));
        var definition = data.definition(Map.of());
        var tokenizer = Tokenizer.prepare(definition);
        if (args[1].equals("--check-classifier")) {
            check(tokenizer.definitionId().equals(args[2]), "altered range identity vector");
            checkOracle(tokenizer, dir);
            return;
        }
        check(tokenizer.definitionId().equals(args[1]), "independent definition identity");
        check(TokenizerDefinition.SCHEMA.equals("burr.llama31-bpe.v1"), "receipt schema");
        check(tokenizer.definitionDigest().equals(args[1].split(":", 2)[1]), "receipt definition digest");
        check(Tokenizer.libraryVersion().orElseThrow().equals(args[2]), "loaded candidate version");
        int chunkings = checkOracle(tokenizer, dir);
        checkPrompts(tokenizer, dir);
        var variants = new java.util.Properties();
        try (var in = Files.newBufferedReader(dir.resolve("variants.properties"))) { variants.load(in); }
        var explicit = data.definition(Map.of("clean_spaces", true, "add_eos_token", false, "add_bos_token", true));
        // Exchange two ordinary control spellings while preserving BOS/EOS roles.
        String firstControl = data.tokens[128002];
        String otherControl = data.tokens[128003];
        data.tokens[128002] = otherControl;
        data.tokens[128003] = firstControl;
        var remapped = Tokenizer.prepare(data.definition(Map.of()));
        check(remapped.definitionId().equals(variants.getProperty("swapped_controls")), "control mapping vector");
        var recognize = new EncodeOptions(false, true);
        expectMismatch(tokenizer.encode(firstControl, recognize), remapped.encode(firstControl, recognize), 0, "control mapping");
        data.tokens[128002] = firstControl;
        data.tokens[128003] = otherControl;
        String saved = data.tokens[0];
        data.tokens[0] = data.tokens[1];
        data.tokens[1] = saved;
        var exchanged = data.definition(Map.of());
        var swapped = Tokenizer.prepare(exchanged);
        check(swapped.definitionId().equals(variants.getProperty("swapped_ids")), "swapped ID vector");
        int[] punctuation = tokenizer.encode("!", EncodeOptions.RAW);
        expectMismatch(punctuation, swapped.encode("!", EncodeOptions.RAW), 1, "swapped IDs");
        expectMismatch(punctuation, tokenizer.encode("!", new EncodeOptions(false, false)), 0, "wrong BOS");
        try (var nativeBytes = input(dir.resolve("pieces0.bin"))) {
            byte[] alteredReference = nativeBytes.readNBytes(Integer.reverseBytes(nativeBytes.readInt()));
            alteredReference[0] ^= 1;
            try {
                comparePiece(0, alteredReference, tokenizer.tokenBytes(0, false));
                throw new AssertionError("Altered reference byte passed");
            } catch (AssertionError mismatch) {
                check("piece 0 first differing byte at 0".equals(mismatch.getMessage()), "reference-byte negative control");
            }
        }
        data.tokens[1] = data.tokens[0];
        data.tokens[0] = saved;
        String merge = data.merges[0];
        data.merges[0] = data.merges[1];
        data.merges[1] = merge;
        check(Tokenizer.prepare(data.definition(Map.of())).definitionId().equals(variants.getProperty("swapped_ranks")), "merge rank vector");
        Arrays.fill(data.tokens, null);
        Arrays.fill(data.types, -1);
        Arrays.fill(data.merges, null);
        check(Tokenizer.prepare(explicit).definitionId().equals(tokenizer.definitionId()), "explicit defaults or mutable arrays");
        try (var workers = Executors.newFixedThreadPool(4)) {
            var results = new java.util.ArrayList<java.util.concurrent.Future<?>>();
            for (int n = 0; n < 8; n++) results.add(workers.submit(() -> { checkPrompts(tokenizer, dir); return null; }));
            for (var result : results) result.get();
        }
        Files.writeString(dir.resolve("stream-comparisons.txt"), Integer.toString(chunkings));
        System.out.println("Burr passed oracle, 4K/32K, identity, ownership and concurrent-caller checks: " + tokenizer.definitionId());
    }
}
