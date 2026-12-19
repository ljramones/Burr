import org.dynamisengine.burrtoken.Tokenizer;
import org.dynamisengine.burrtoken.TokenizerDefinition;
import org.dynamisengine.burrtoken.conformance.ConformanceSuite;

import java.util.Arrays;
import java.util.Map;

/** A separate Maven consumer instantiates and uses the offline runtime with synthetic caller data. */
public final class ConsumerSmoke {
    public static void main(String[] args) {
        String[] tokens = new String[128256];
        int[] types = new int[tokens.length];
        Arrays.fill(types, 1);
        int extra = 256;
        for (int b = 0; b < 256; b++) {
            boolean direct = (b >= 33 && b <= 126) || (b >= 161 && b <= 172) || b >= 174;
            tokens[b] = Character.toString(direct ? b : extra++);
        }
        for (int i = 256; i < tokens.length; i++) tokens[i] = "p" + i;
        int[] controls = {128000, 128001, 128008, 128009};
        String[] names = {"<|begin_of_text|>", "<|end_of_text|>", "<|eom_id|>", "<|eot_id|>"};
        for (int i = 0; i < controls.length; i++) {
            tokens[controls[i]] = names[i];
            types[controls[i]] = 3;
        }
        var definition = new TokenizerDefinition("gpt2", "llama-bpe", Map.of(), tokens, types, new String[0], 128000, 128009);
        var tokenizer = Tokenizer.prepare(definition);
        var ids = tokenizer.encode("A!", org.dynamisengine.burrtoken.EncodeOptions.RAW);
        if (!Arrays.equals(ids, new int[]{128000, 65, 33}) || !tokenizer.decode(ids, false).equals("A!")) {
            throw new AssertionError("Consumer encode/decode failed");
        }
        if (!Tokenizer.libraryVersion().orElseThrow().equals(args[0])
                || !ConformanceSuite.class.getPackage().getImplementationVersion().equals(args[0])) {
            throw new AssertionError("Incorrect resolved artifact versions");
        }
        System.out.println("Independent Maven consumer loaded runtime and conformance " + args[0]);
    }
}
