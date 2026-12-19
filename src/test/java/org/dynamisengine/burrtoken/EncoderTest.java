package org.dynamisengine.burrtoken;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Random;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.Executors;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The packed encoder, with and without memory, must return the reference encoder's IDs. */
class EncoderTest {
    private static final int BOS = 128000;
    private static final EncodeOptions PLAIN = new EncodeOptions(false, false), CONTROLS = new EncodeOptions(true, true);
    private static final int[][] POOLS = {
        "abcABC 're0123456789\t\r\n!?é中🚀́ \u0085 　٣Ⅷ½".codePoints().toArray(),
        " \n\r\t \u000b\f".codePoints().toArray(),
        "aé中 '''.sStTmMdDrReEvVlLſK".codePoints().toArray(),
        "!!.\n\n\r  a1".codePoints().toArray(),
        "?é🚀? a".codePoints().toArray(),
    };
    private static String[] vocabulary, merges;
    private static int[] types;
    private static Tokenizer tokenizer;

    /** A full-size vocabulary learned at random, so that merges of every length compete. */
    @BeforeAll static void prepare() {
        vocabulary = new String[128256];
        types = new int[vocabulary.length];
        Arrays.fill(types, 1);
        int extra = 256;
        String[] glyphs = new String[256];
        for (int b = 0; b < 256; b++) {
            boolean visible = b >= 33 && b <= 126 || b >= 161 && b <= 172 || b >= 174;
            glyphs[b] = vocabulary[b] = Character.toString(visible ? b : extra++);
        }
        var random = new Random(1);
        var seen = new HashSet<>(List.of(glyphs));
        var common = new ArrayList<String>();
        for (byte b : " etaoinshrdlu'ETA012.!\n".getBytes(StandardCharsets.UTF_8)) common.add(glyphs[b & 255]);
        // Every pair of common bytes comes first, so ordinary words merge. Later rules join what earlier ones made.
        var pairs = new ArrayList<String[]>();
        for (String left : common) for (String right : common) pairs.add(new String[]{left, right});
        Collections.shuffle(pairs, random);
        var rules = new ArrayList<String>();
        for (int id = 256; id < 60_000; ) {
            String left, right;
            if (id - 256 < pairs.size()) {
                left = pairs.get(id - 256)[0];
                right = pairs.get(id - 256)[1];
            } else {
                left = common.get(random.nextInt(common.size()));
                right = common.get(random.nextInt(common.size()));
            }
            if (left.length() + right.length() > 40 || !seen.add(left + right)) continue;
            vocabulary[id++] = left + right;
            rules.add(left + " " + right);
            if (id < 4_000 || id % 16 == 0) common.add(left + right);
        }
        for (int id = 60_000; id < vocabulary.length; id++) vocabulary[id] = "unused" + id;
        String[] names = {"<|begin_of_text|>", "<|end_of_text|>", "<|eom_id|>", "<|eot_id|>"};
        int[] ids = {BOS, 128001, 128008, 128009};
        for (int i = 0; i < ids.length; i++) {
            vocabulary[ids[i]] = names[i];
            types[ids[i]] = 3;
        }
        merges = rules.toArray(String[]::new);
        tokenizer = tokenizer(merges);
    }

    private static Tokenizer tokenizer(String[] rules) {
        return Tokenizer.prepare(new TokenizerDefinition("gpt2", "llama-bpe", Map.of(), vocabulary, types, rules,
                BOS, 128009));
    }

    private interface Encoding { int[] encode(String text, EncodeOptions options); }

    private static PackedEncoder packed(boolean vector, int bits, WordTable words) {
        return new PackedEncoder(words.vocabulary, words, bits, vector);
    }

    /** Every way to encode, on both the vector and the scalar path. */
    private static List<Encoding> encodings() {
        var all = new ArrayList<Encoding>(List.of(tokenizer::encode, tokenizer.newEncoder()::encode,
                tokenizer.newEncoder(tokenizer.newWordTable(8))::encode));
        for (boolean vector : PackedEncoder.vectorModule() ? new boolean[]{true, false} : new boolean[]{false}) {
            for (int bits : new int[]{4, PackedEncoder.MOST_RECENT_BITS}) {
                var encoder = packed(vector, bits, tokenizer.newWordTable(1));
                all.add((text, options) -> tokenizer.encode(encoder, text, options));
            }
        }
        return all;
    }

    private static void check(List<Encoding> encodings, String text, EncodeOptions options) {
        int[] expected = tokenizer.encodeReference(text, options);
        for (int i = 0; i < encodings.size(); i++) {
            for (int repeat = 0; repeat < 2; repeat++) {
                int[] actual = encodings.get(i).encode(text, options);
                if (!Arrays.equals(expected, actual)) {
                    fail("encoding " + i + " differs at " + Arrays.mismatch(expected, actual) + " in " + text);
                }
                // A caller may change its result without changing a later one.
                Arrays.fill(actual, -1);
            }
        }
    }

    @Test void theVectorPathRunsInThisBuild() {
        assertEquals(Tokenizer.EncoderPath.VECTOR, tokenizer.encoderPath());
    }

    @Test void windowEdgesMatchTheReference() {
        var encodings = encodings();
        String[] tails = {"'re  12345\t\r\n   !?\nZ", "'s's'LL'ſx", "!!\n\n \n x", " \n \t\n  y", "1234567 89", "é中 🚀́"};
        for (int n = 0; n <= 130; n++) {
            for (String fill : new String[]{"a", " ", "\n", "!", "7", "ab ", "- "}) {
                String prefix = fill.repeat(n).substring(0, n);
                for (String tail : tails) check(encodings, prefix + tail + prefix, PLAIN);
            }
        }
        for (String text : new String[]{"", "abab".repeat(2048), "=".repeat(5000) + "\n".repeat(300) + " ".repeat(300)}) {
            check(encodings, text, EncodeOptions.RAW);
        }
    }

    @Test void charactersMatchTheReference() {
        var encodings = encodings();
        for (int cp = 0; cp < 0x110000; cp++) {
            if (cp == 0xd800) cp = 0xe000;
            if (cp > 0x500 && cp % (cp < 0x10000 ? 37 : 2111) != 0) continue;
            String c = Character.toString(cp);
            check(encodings, "a" + c + "b" + c + c + " " + c + "1" + c + "\n" + c + " x'" + c, PLAIN);
        }
    }

    @Test void randomTextAndControlsMatchTheReference() {
        var encodings = encodings();
        var random = new Random(20261217);
        String letters = "etaoinshrdlu";
        for (int i = 0; i < 12_000; i++) {
            int[] pool = POOLS[random.nextInt(POOLS.length)];
            var text = new StringBuilder();
            int length = random.nextInt(i % 50 == 0 ? 600 : 100);
            for (int j = 0; j < length; j++) {
                int kind = random.nextInt(40);
                if (kind == 0) text.append("x".repeat(random.nextInt(90)));
                else if (kind == 1) text.append(i % 2 == 0 ? "<|eot_id|>" : "<|eot_id");
                else if (kind < 12) {
                    text.append(' ');
                    for (int k = random.nextInt(40); k > 0; k--) text.append(letters.charAt(random.nextInt(letters.length())));
                } else text.appendCodePoint(pool[random.nextInt(pool.length)]);
            }
            check(encodings, text.toString(), i % 3 == 0 ? CONTROLS : EncodeOptions.RAW);
        }
    }

    /** Words that differ in one byte anywhere must never take each other's IDs. */
    @Test void everyByteOfAWordCounts() {
        var encodings = encodings();
        for (int length = 1; length <= 40; length++) {
            var text = new StringBuilder();
            for (int i = 0; i < length; i++) {
                for (char c : "etao".toCharArray()) {
                    var word = new StringBuilder("etaoinshrdlu".repeat(4).substring(0, length));
                    word.setCharAt(i, c);
                    text.append(word).append('\n');
                }
            }
            check(encodings, text.toString(), PLAIN);
        }
    }

    /** More pieces than may wait, with equal ones before and after the queue empties, in tables that keep few of them. */
    @Test void waitingPiecesKeepTheirPlaces() {
        var encodings = encodings();
        var random = new Random(31);
        String letters = "etaoinshrdlu";
        for (int round = 0; round < 60; round++) {
            var words = new String[round % 3 == 0 ? 40 : 900];
            for (int i = 0; i < words.length; i++) {
                // Short words, some with more IDs than an entry holds, then words of up to 61 bytes, then longer ones.
                int kind = random.nextInt(20), length = 1 + random.nextInt(kind < 14 ? 15 : kind < 18 ? 61 : 130);
                var word = new StringBuilder(" ");
                for (int k = 1; k < length; k++) {
                    word.append(kind % 4 == 3 ? "qzxjk".charAt(random.nextInt(5)) : letters.charAt(random.nextInt(letters.length())));
                }
                words[i] = word.toString();
            }
            var text = new StringBuilder();
            for (int i = 0; i < 1_500; i++) {
                text.append(words[i < words.length ? i : random.nextInt(words.length)]);
                if (i % 400 == 399) text.append("<|eot_id|>");
            }
            check(encodings, text.toString(), round % 2 == 0 ? CONTROLS : PLAIN);
        }
    }

    /** One ID for each byte, where usual text has one for every four or five. */
    @Test void outputGrowsWhenEveryByteIsAnId() {
        var encodings = encodings();
        for (String unit : new String[]{"=", "= ", "=\n", "=a~b", "中=", "é", "🚀", "q=z=", "x".repeat(70) + "="}) {
            for (int n : new int[]{1, 60, 64, 300, 5_000}) check(encodings, unit.repeat(n), CONTROLS);
        }
    }

    @Test void anEncoderWorksAgainAfterAnErrorInsideACall() throws Exception {
        String text = "some words that merge and sesameopensesameopen, some words that merge";
        for (String broken : new String[]{"spans", "pool", "parts"}) {
            var encoder = packed(PackedEncoder.vectorModule(), PackedEncoder.MOST_RECENT_BITS, tokenizer.newWordTable(1));
            if (broken.equals("parts")) tokenizer.encode(encoder, "warm up the lanes sesame", PLAIN);
            var field = PackedEncoder.class.getDeclaredField(broken);
            field.setAccessible(true);
            field.set(encoder, null);
            assertThrows(NullPointerException.class, () -> tokenizer.encode(encoder, text, PLAIN));
            for (int i = 0; i < 2; i++) {
                assertArrayEquals(tokenizer.encodeReference(text, PLAIN), tokenizer.encode(encoder, text, PLAIN));
            }
        }
    }

    @Test void manyControlsStayFast() {
        String text = "<|eot_id|>a".repeat(200_000);
        assertTimeoutPreemptively(java.time.Duration.ofSeconds(10),
                () -> assertEquals(400_001, tokenizer.encode(text, CONTROLS).length));
    }

    @Test void malformedTextIsReportedAtItsPlace() {
        for (String text : new String[]{"🚀\ud800", "a\udc00b", "\ud83d", "?\ud83d?", "é\udc00",
                "a".repeat(70) + "\ud83d", "🚀<|eot_id|>é\ud83d<|eot_id|>"}) {
            var expected = failure(() -> tokenizer.encodeReference(text, CONTROLS));
            for (Encoding encoding : encodings()) {
                var actual = failure(() -> encoding.encode(text, CONTROLS));
                assertEquals(expected.code(), actual.code());
                assertEquals(expected.unit(), actual.unit());
                assertEquals(expected.position(), actual.position());
                assertArrayEquals(tokenizer.encodeReference("after failure", PLAIN), encoding.encode("after failure", PLAIN));
            }
        }
        var encoder = tokenizer.newEncoder();
        assertEquals(TokenizerFailure.Code.INCOMPATIBLE_OPTIONS, failure(() -> encoder.encode("a", null)).code());
        assertEquals(TokenizerFailure.Code.MALFORMED_INPUT, failure(() -> encoder.encode(null, PLAIN)).code());
    }

    private static TokenizerFailure failure(Runnable call) {
        return assertInstanceOf(TokenizerFailure.class, assertThrows(RuntimeException.class, call::run));
    }

    @Test void clearLeavesNoTextBehind() throws Exception {
        String secret = "sesame opensesameopensesame";
        var encoder = packed(PackedEncoder.vectorModule(), PackedEncoder.MOST_RECENT_BITS, tokenizer.newWordTable(1));
        tokenizer.encode(encoder, secret.repeat(40), PLAIN);
        assertTrue(holdsText(encoder));
        encoder.clear();
        assertFalse(holdsText(encoder));
        assertArrayEquals(tokenizer.encodeReference(secret, PLAIN), tokenizer.encode(encoder, secret, PLAIN));
    }

    /** True if any buffer or table of the encoder holds something other than zeros. */
    private static boolean holdsText(PackedEncoder encoder) throws Exception {
        for (var field : PackedEncoder.class.getDeclaredFields()) {
            if (java.lang.reflect.Modifier.isStatic(field.getModifiers())) continue;
            field.setAccessible(true);
            Object value = field.get(encoder);
            boolean empty = switch (value) {
                case long[] a -> Arrays.stream(a).allMatch(x -> x == 0);
                case int[] a -> Arrays.stream(a).allMatch(x -> x == 0);
                case byte[] a -> Arrays.equals(a, new byte[a.length]);
                case Object[] a -> Arrays.stream(a).allMatch(x -> x == null);
                case null, default -> true;
            };
            if (!empty) return true;
        }
        return false;
    }

    @Test void workersCanFillOneWordTableAtOnce() throws Exception {
        var random = new Random(7);
        String letters = "etaoinshrdlu";
        var texts = new String[300];
        for (int i = 0; i < texts.length; i++) {
            var text = new StringBuilder();
            for (int w = 0; w < 120; w++) {
                text.append(' ');
                for (int k = random.nextInt(w % 4 == 0 ? 31 : 12); k >= 0; k--) text.append(letters.charAt(random.nextInt(letters.length())));
            }
            texts[i] = text.toString();
        }
        int[][] expected = Arrays.stream(texts).map(t -> tokenizer.encodeReference(t, PLAIN)).toArray(int[][]::new);
        int workers = 8;
        try (var pool = Executors.newFixedThreadPool(workers)) {
            for (int round = 0; round < 30; round++) {
                var words = tokenizer.newWordTable(round % 2 == 0 ? 1 : 8);
                var go = new CountDownLatch(1);
                var jobs = new ArrayList<Callable<Void>>();
                for (int w = 0; w < workers; w++) {
                    jobs.add(() -> {
                        var encoder = tokenizer.newEncoder(words);
                        go.await();
                        for (int i = 0; i < texts.length; i++) {
                            assertArrayEquals(expected[i], encoder.encode(texts[i], PLAIN));
                        }
                        return null;
                    });
                }
                var results = jobs.stream().map(pool::submit).toList();
                go.countDown();
                for (var result : results) result.get();
            }
        }
    }

    @Test void wordTablesStayWithTheirTokenizerAndSize() {
        var words = tokenizer.newWordTable(40);
        assertTrue(words.bytes() <= 40L << 20 && words.bytes() > 20L << 20);
        var other = tokenizer(new String[0]);
        assertEquals(TokenizerFailure.Code.INCOMPATIBLE_OPTIONS, failure(() -> other.newEncoder(words)).code());
        assertThrows(IllegalArgumentException.class, () -> tokenizer.newWordTable(0));
    }

    @Test void definitionsOutsideThePackedLayoutUseTheReference() {
        String[] reversed = merges.clone();
        for (int i = 0; i < 2; i++) {
            String rule = reversed[i];
            reversed[i] = reversed[3 - i];
            reversed[3 - i] = rule;
        }
        var other = tokenizer(reversed);
        assertEquals(Tokenizer.EncoderPath.REFERENCE, other.encoderPath());
        String text = "these aren't the 12345 lines\n\n we sought";
        int[] expected = other.encodeReference(text, EncodeOptions.RAW);
        assertArrayEquals(expected, other.encode(text, EncodeOptions.RAW));
        var encoder = other.newEncoder(other.newWordTable(1));
        assertArrayEquals(expected, encoder.encode(text, EncodeOptions.RAW));
        encoder.clear();
    }
}
