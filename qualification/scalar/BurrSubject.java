import org.dynamisengine.burr.EncodeOptions;
import org.dynamisengine.burr.Tokenizer;
import org.dynamisengine.burr.conformance.ConformanceSuite;

/** Test adapter for the standalone library. EI supplies its own facade to this same suite. */
record BurrSubject(Tokenizer tokenizer) implements ConformanceSuite.Subject {
    public static void main(String[] args) throws Exception {
        var subject = new BurrSubject(ScalarParity.readTokenizer(java.nio.file.Path.of(args[0])));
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
