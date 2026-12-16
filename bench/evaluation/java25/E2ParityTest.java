import java.nio.file.Path;
import java.util.Arrays;
import java.util.Random;

import org.dynamisengine.burr.E2Encoder;
import org.dynamisengine.burr.EncodeOptions;
import org.dynamisengine.burr.Tokenizer;
import org.dynamisengine.burr.TokenizerFailure;
import org.dynamisengine.burr.conformance.ConformanceSuite;

/** Untimed replay of the same cases in a fresh JVM for each research mode. */
public record E2ParityTest(E2Encoder encoder) implements ConformanceSuite.Subject {
    public static void main(String[] args) throws Exception {
        E2Encoder.Mode mode = E2Encoder.Mode.valueOf(args[0]);
        var definition = ScalarParity.readDefinition(Path.of(args[1]));
        var encoder = new E2Encoder(definition, args[2], mode);
        var subject = new E2ParityTest(encoder);
        var result = ConformanceSuite.verify(subject);
        subject.checkBoundaries();
        var coverage = encoder.coverage();
        if ((mode == E2Encoder.Mode.VECTOR) != (coverage.vectorPoints() > 0)) {
            throw new AssertionError("Unexpected vector coverage");
        }
        if (coverage.referenceCalls() == 0 || (mode != E2Encoder.Mode.REFERENCE && coverage.scalarPoints() == 0)) {
            throw new AssertionError("Missing fallback coverage");
        }
        System.out.println(mode + " " + result + " " + coverage);
    }

    private void checkBoundaries() {
        for (int cp = 0; cp < 128; cp++) {
            compare(Character.toString(cp).repeat(33) + "abc123", false);
        }
        for (int n = 0; n <= 65; n++) {
            String prefix = "a".repeat(n);
            compare(prefix + "'re  12345\t\r\n   !?\nZ", true);
            compare(prefix + "É中🚀\u0301\u00a0" + prefix, false);
            compare(prefix + "<|eot_id|>" + prefix, false);
        }
        Random rng = new Random(20261216);
        int[] alphabet = "abcABC 're0123456789\t\r\n!?é中🚀\u0301".codePoints().toArray();
        for (int i = 0; i < 512; i++) {
            var text = new StringBuilder();
            int length = rng.nextInt(512);
            for (int j = 0; j < length; j++) text.appendCodePoint(alphabet[rng.nextInt(alphabet.length)]);
            compare(text.toString(), rng.nextBoolean());
        }
        compare("abab".repeat(2048), false);
        compare("", false);
        compare("a", true);
        try {
            encode("🚀\ud800", false, false);
            throw new AssertionError("Unpaired surrogate accepted");
        } catch (IllegalArgumentException failure) {
            if (!(failure instanceof TokenizerFailure detail)
                    || detail.code() != TokenizerFailure.Code.MALFORMED_INPUT || detail.position() != 2) {
                throw failure;
            }
        }
        compare("after failure", true);
    }

    private void compare(String text, boolean bos) {
        int[] expected = reference().encode(text, new EncodeOptions(bos, false));
        int[] actual = encode(text, bos, false);
        int mismatch = Arrays.mismatch(expected, actual);
        if (mismatch >= 0) throw new AssertionError("First differing ID at " + mismatch);
        if (actual.length > 0) actual[0] = -1;
        if (!Arrays.equals(expected, encode(text, bos, false))) throw new AssertionError("Output aliasing");
    }

    private Tokenizer reference() { return encoder.reference(); }
    public int[] encode(String text, boolean bos, boolean special) {
        return encoder.encode(text, new EncodeOptions(bos, special));
    }
    public String decode(int[] ids, boolean render) { return reference().decode(ids, render); }
    public byte[] tokenBytes(int id, boolean render) { return reference().tokenBytes(id, render); }
    public int vocabularySize() { return reference().vocabularySize(); }
    public boolean isEndOfGeneration(int id) { return reference().isEndOfGeneration(id); }
}
