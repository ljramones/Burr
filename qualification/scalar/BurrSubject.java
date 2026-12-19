import org.dynamisengine.burrtoken.EncodeOptions;
import org.dynamisengine.burrtoken.Tokenizer;
import org.dynamisengine.burrtoken.conformance.ConformanceSuite;

/** Test adapter for the standalone library. EI supplies its own facade to this same suite. */
record BurrSubject(Tokenizer tokenizer) implements ConformanceSuite.Subject {
    public static void main(String[] args) throws Exception {
        var definition = ScalarParity.readDefinition(java.nio.file.Path.of(args[0]));
        var subject = new BurrSubject(Tokenizer.prepare(definition, args[1]));
        try {
            Tokenizer.prepare(definition, org.dynamisengine.burrtoken.TokenizerDefinition.SCHEMA + ":" + "0".repeat(64));
            throw new AssertionError("Incompatible definition pin accepted");
        } catch (IllegalArgumentException mismatch) {
            if (!(mismatch instanceof org.dynamisengine.burrtoken.TokenizerFailure failure)
                    || failure.code() != org.dynamisengine.burrtoken.TokenizerFailure.Code.IDENTITY_MISMATCH) throw mismatch;
        }
        System.out.println("Packaged conformance replay: " + ConformanceSuite.verify(subject));
    }

    public int[] encode(String text, boolean bos, boolean special) {
        return tokenizer.encode(text, new EncodeOptions(bos, special));
    }
    public String decode(int[] ids, boolean render) { return tokenizer.decode(ids, render); }
    public byte[] tokenBytes(int id, boolean render) { return tokenizer.tokenBytes(id, render); }
    public int vocabularySize() { return tokenizer.vocabularySize(); }
    public boolean isEndOfGeneration(int id) { return tokenizer.isEndOfGeneration(id); }
}
