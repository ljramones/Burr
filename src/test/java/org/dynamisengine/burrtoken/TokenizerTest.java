package org.dynamisengine.burrtoken;

import java.util.Arrays;
import java.util.Map;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TokenizerTest {
    private static Tokenizer tokenizer;
    private static String[] vocabulary;
    private static int[] tokenTypes;

    @BeforeAll static void prepareByteVocabulary() {
        String[] tokens = new String[128256];
        int[] types = new int[tokens.length];
        Arrays.fill(types, 1);
        int extra = 256;
        for (int b = 0; b < 256; b++) {
            boolean visible = (b >= 33 && b <= 126) || (b >= 161 && b <= 172) || b >= 174;
            tokens[b] = Character.toString(visible ? b : extra++);
        }
        for (int i = 256; i < tokens.length; i++) tokens[i] = "piece" + i;
        int[] ids = {128000, 128001, 128008, 128009};
        String[] names = {"<|begin_of_text|>", "<|end_of_text|>", "<|eom_id|>", "<|eot_id|>"};
        for (int i = 0; i < ids.length; i++) {
            tokens[ids[i]] = names[i];
            types[ids[i]] = 3;
        }
        vocabulary = tokens;
        tokenTypes = types;
        tokenizer = Tokenizer.prepare(new TokenizerDefinition("gpt2", "llama-bpe", Map.of(),
                tokens, types, new String[0], ids[0], ids[3]));
    }

    @Test void rawTextAndLiteralControls() {
        assertArrayEquals(new int[]{128000}, tokenizer.encode("", EncodeOptions.RAW));
        assertArrayEquals(new int[]{128000, 128000}, tokenizer.encode("<|begin_of_text|>", new EncodeOptions(true, true)));
        assertEquals("<|end_of_text|>", tokenizer.decode(tokenizer.encode("<|end_of_text|>", EncodeOptions.RAW), false));
        assertThrows(IllegalArgumentException.class, () -> tokenizer.encode("\ud800", EncodeOptions.RAW));
        assertThrows(IndexOutOfBoundsException.class, () -> tokenizer.tokenBytes(-1, false));
    }

    @Test void streamsAreIndependentAndTerminal() {
        var a = tokenizer.newDecoder(false);
        var b = tokenizer.newDecoder(false);
        assertEquals("", a.accept(0xe2));
        assertEquals("", b.accept(0xe2, 0x82));
        assertEquals("€", a.accept(0x82, 0xac));
        b.abort();
        assertThrows(IllegalStateException.class, b::finish);
        assertEquals("", a.finish());
        assertThrows(IllegalStateException.class, () -> a.accept(1));
        assertThrows(IllegalStateException.class, a::finish);
        var c = tokenizer.newDecoder(false);
        assertEquals("", c.accept(0xe2));
        assertEquals("\ufffd", c.finish());
        var bad = tokenizer.newDecoder(false);
        assertThrows(IndexOutOfBoundsException.class, () -> bad.accept(0xe2, 128256));
        assertThrows(IllegalStateException.class, bad::finish);
    }

    @Test void cleanupAndMalformedBytesAcrossEverySplit() {
        int[][] cases = {
                tokenizer.encode("a  ' 'm  . ? 're 've 's '", EncodeOptions.RAW),
                {0xe2, 128009, 0x82, 0xac, 32, 33, 0xff, 0xc0, 0xf0, 0x9f},
                {0xed, 0xa0, 0x80, 0xf4, 0x90, 0x80, 0x80}, {}
        };
        for (int[] ids : cases) {
            for (boolean render : new boolean[]{false, true}) {
                String expected = tokenizer.decode(ids, render);
                for (int split = 0; split <= ids.length; split++) {
                    var stream = tokenizer.newDecoder(render);
                    String actual = stream.accept(Arrays.copyOf(ids, split))
                            + stream.accept(Arrays.copyOfRange(ids, split, ids.length)) + stream.finish();
                    assertEquals(expected, actual);
                }
            }
        }
    }

    @Test void unsupportedRulesAndInvalidDefinitionsFailDuringPreparation() {
        assertThrows(IllegalArgumentException.class, () -> new TokenizerDefinition(
                "gpt2", "another-profile", Map.of(), new String[0], new int[0], new String[0], 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new TokenizerDefinition(
                "gpt2", "llama-bpe", Map.of("clean_spaces", false), new String[0], new int[0], new String[0], 0, 0));
        assertThrows(IllegalArgumentException.class, () -> new TokenizerDefinition(
                "gpt2", "llama-bpe", Map.of(), new String[0], new int[0], new String[0], 0, 0));
    }

    @Test void errorsCarryStableCodesAndPositions() {
        String prefix = "🚀<|begin_of_text|>";
        Throwable failure = assertThrows(IllegalArgumentException.class,
                () -> tokenizer.encode(prefix + "\ud800", new EncodeOptions(false, true)));
        var error = assertInstanceOf(TokenizerFailure.class, failure);
        assertEquals(TokenizerFailure.Code.MALFORMED_INPUT, error.code());
        assertEquals(TokenizerFailure.Unit.UTF16_INDEX, error.unit());
        assertEquals(prefix.length(), error.position());
        var stream = tokenizer.newDecoder(false);
        stream.accept(1, 2);
        error = assertInstanceOf(TokenizerFailure.class, assertThrows(IndexOutOfBoundsException.class,
                () -> stream.accept(3, 128256)));
        assertEquals(TokenizerFailure.Code.UNKNOWN_ID, error.code());
        assertEquals(TokenizerFailure.Unit.TOKEN_INDEX, error.unit());
        assertEquals(3, error.position());
        assertCode(TokenizerFailure.Code.INVALID_STREAM_STATE, stream::finish);
        assertCode(TokenizerFailure.Code.INCOMPATIBLE_OPTIONS, () -> tokenizer.encode("hi", null));
    }

    @Test void definitionBoundsAndInconsistentDataAreRejected() {
        String[] overlength = vocabulary.clone();
        overlength[2] = "x".repeat(4097);
        assertCode(TokenizerFailure.Code.LIMIT_EXCEEDED, () -> prepare(overlength, new String[0]));
        assertCode(TokenizerFailure.Code.LIMIT_EXCEEDED, () -> prepare(vocabulary, new String[1_000_001]));
        String[] duplicate = vocabulary.clone();
        duplicate[1] = duplicate[0];
        assertCode(TokenizerFailure.Code.INVALID_DEFINITION, () -> prepare(duplicate, new String[0]));
        assertCode(TokenizerFailure.Code.INVALID_DEFINITION, () -> prepare(vocabulary, new String[]{"ab"}));
        assertCode(TokenizerFailure.Code.UNSUPPORTED_RULE, () -> new TokenizerDefinition(
                "gpt2", "llama-bpe", Map.of("normalizer.nfc", true), vocabulary, tokenTypes, new String[0], 128000, 128009));
    }

    @Test void outputsBelongToTheCaller() {
        int[] first = tokenizer.encode("A", EncodeOptions.RAW);
        first[0] = 65;
        byte[] byteA = tokenizer.tokenBytes(65, false);
        byteA[0] = 90;
        assertArrayEquals(new int[]{128000, 65}, tokenizer.encode("A", EncodeOptions.RAW));
        assertArrayEquals(new byte[]{65}, tokenizer.tokenBytes(65, false));
    }

    @Test void identityIsCheckedBeforeReturningAPreparedTokenizer() {
        var def = new TokenizerDefinition("gpt2", "llama-bpe", Map.of(), vocabulary, tokenTypes, new String[0], 128000, 128009);
        assertEquals(tokenizer.definitionId(), Tokenizer.prepare(def, tokenizer.definitionId()).definitionId());
        assertCode(TokenizerFailure.Code.IDENTITY_MISMATCH,
                () -> Tokenizer.prepare(def, TokenizerDefinition.SCHEMA + ":" + "0".repeat(64)));
    }

    private static Tokenizer prepare(String[] tokens, String[] merges) {
        return Tokenizer.prepare(new TokenizerDefinition("gpt2", "llama-bpe", Map.of(),
                tokens, tokenTypes, merges, 128000, 128009));
    }

    private static void assertCode(TokenizerFailure.Code code, org.junit.jupiter.api.function.Executable call) {
        var exception = assertThrows(RuntimeException.class, call);
        assertEquals(code, assertInstanceOf(TokenizerFailure.class, exception).code());
    }
}
