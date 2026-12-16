import org.dynamisengine.burr.EncodeOptions;
import org.dynamisengine.burr.Tokenizer;
import org.dynamisengine.burr.TokenizerDefinition;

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

    private static void checkOracle(Tokenizer tokenizer, Path dir) throws Exception {
        var hex = HexFormat.of();
        var rows = Files.readAllLines(dir.resolve("oracle.tsv"));
        check(rows.size() == 2661, "required oracle row count");
        for (String row : rows.subList(1, rows.size())) {
            String[] f = row.split("\t", -1);
            String text = new String(hex.parseHex(f[3]), StandardCharsets.UTF_8);
            int[] ids = tokenizer.encode(text, new EncodeOptions(f[1].equals("1"), f[2].equals("1")));
            int[] expected = f[4].isEmpty() ? new int[0] : Arrays.stream(f[4].split(",")).mapToInt(Integer::parseInt).toArray();
            compare(expected, ids, f[0]);
            for (int mode = 0; mode < 2; mode++) {
                String decoded = tokenizer.decode(ids, mode == 1);
                String nativeText = new String(hex.parseHex(f[5 + mode]), StandardCharsets.UTF_8);
                check(decoded.equals(nativeText), "decode " + f[0]);
                checkChunks(tokenizer, ids, nativeText, mode == 1, f[0]);
            }
        }
        var eog = new HashSet<Integer>();
        for (int mode = 0; mode < 2; mode++) {
            try (var pieces = input(dir.resolve("pieces" + mode + ".bin"))) {
                for (int id = 0; id < tokenizer.vocabularySize(); id++) {
                    int n = Integer.reverseBytes(pieces.readInt());
                    byte[] expected = pieces.readNBytes(n);
                    check(expected.length == n && Arrays.equals(expected, tokenizer.tokenBytes(id, mode == 1)), "piece " + id);
                    if (tokenizer.isEndOfGeneration(id)) eog.add(id);
                }
                check(pieces.read() == -1, "piece file length");
            }
        }
        check(eog.equals(Set.of(128001, 128008, 128009)), "EOG set");
    }

    private static void checkChunks(Tokenizer tokenizer, int[] ids, String expected, boolean render, String label) {
        if (ids.length <= 16) {
            for (int split = 0; split <= ids.length; split++) {
                var decoder = tokenizer.newDecoder(render);
                String result = decoder.accept(Arrays.copyOf(ids, split))
                        + decoder.accept(Arrays.copyOfRange(ids, split, ids.length)) + decoder.finish();
                check(result.equals(expected), "stream split " + split + " in " + label);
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
        }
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

    static Tokenizer readTokenizer(Path dir) throws Exception {
        return Tokenizer.prepare(Input.read(dir.resolve("definition.bin")).definition(Map.of()));
    }

    public static void main(String[] args) throws Exception {
        Path dir = Path.of(args[0]);
        Input data = Input.read(dir.resolve("definition.bin"));
        var tokenizer = Tokenizer.prepare(data.definition(Map.of()));
        if (args.length == 2 && args[1].equals("--check-classifier")) {
            checkOracle(tokenizer, dir);
            return;
        }
        check(tokenizer.definitionId().equals(args[1]), "independent definition identity");
        check(TokenizerDefinition.SCHEMA.equals("burr.llama31-bpe.v1"), "receipt schema");
        check(tokenizer.definitionDigest().equals(args[1].split(":", 2)[1]), "receipt definition digest");
        check(Tokenizer.libraryVersion().orElseThrow().equals(args[2]), "loaded candidate version");
        checkOracle(tokenizer, dir);
        checkPrompts(tokenizer, dir);
        var explicit = data.definition(Map.of("clean_spaces", true, "add_eos_token", false, "add_bos_token", true));
        // Exchange two ordinary control spellings while preserving BOS/EOS roles.
        String firstControl = data.tokens[128002];
        String otherControl = data.tokens[128003];
        data.tokens[128002] = otherControl;
        data.tokens[128003] = firstControl;
        var remapped = Tokenizer.prepare(data.definition(Map.of()));
        check(!remapped.definitionId().equals(tokenizer.definitionId()), "changed control mapping");
        var recognize = new EncodeOptions(false, true);
        expectMismatch(tokenizer.encode(firstControl, recognize), remapped.encode(firstControl, recognize), 0, "control mapping");
        data.tokens[128002] = firstControl;
        data.tokens[128003] = otherControl;
        String saved = data.tokens[0];
        data.tokens[0] = data.tokens[1];
        data.tokens[1] = saved;
        var swapped = Tokenizer.prepare(data.definition(Map.of()));
        check(!swapped.definitionId().equals(tokenizer.definitionId()), "swapped IDs retain digest");
        int[] punctuation = tokenizer.encode("!", EncodeOptions.RAW);
        expectMismatch(punctuation, swapped.encode("!", EncodeOptions.RAW), 1, "swapped IDs");
        expectMismatch(punctuation, tokenizer.encode("!", new EncodeOptions(false, false)), 0, "wrong BOS");
        byte[] damaged = tokenizer.tokenBytes(0, false);
        damaged[0] ^= 1;
        check(Arrays.mismatch(damaged, tokenizer.tokenBytes(0, false)) == 0, "reference byte control");
        String merge = data.merges[0];
        data.merges[0] = data.merges[1];
        data.merges[1] = merge;
        check(!Tokenizer.prepare(data.definition(Map.of())).definitionId().equals(swapped.definitionId()), "changed merge priority");
        Arrays.fill(data.tokens, null);
        Arrays.fill(data.types, -1);
        Arrays.fill(data.merges, null);
        check(Tokenizer.prepare(explicit).definitionId().equals(tokenizer.definitionId()), "explicit defaults or mutable arrays");
        try (var workers = Executors.newFixedThreadPool(4)) {
            var results = new java.util.ArrayList<java.util.concurrent.Future<?>>();
            for (int n = 0; n < 8; n++) results.add(workers.submit(() -> { checkPrompts(tokenizer, dir); return null; }));
            for (var result : results) result.get();
        }
        System.out.println("Burr passed oracle, 4K/32K, identity, ownership and concurrent-caller checks: " + tokenizer.definitionId());
    }
}
