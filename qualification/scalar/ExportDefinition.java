package org.dynamisengine.nn.inference.llama31metal;

import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Test-only export from the pinned engine. The candidate runs in a separate process. */
public final class ExportDefinition {
    public static void main(String[] args) throws Exception {
        try (var file = Gguf.open(Path.of(args[0]));
             var out = new DataOutputStream(new BufferedOutputStream(Files.newOutputStream(Path.of(args[1]))))) {
            LlamaTokenizer.from(file); // Validate the profile and effective flags using the historical engine.
            out.writeInt(file.integer("tokenizer.ggml.bos_token_id"));
            out.writeInt(file.integer("tokenizer.ggml.eos_token_id"));
            var tokens = file.strings("tokenizer.ggml.tokens");
            int[] types = file.integers("tokenizer.ggml.token_type");
            out.writeInt(tokens.length);
            for (int i = 0; i < tokens.length; i++) {
                writeText(out, tokens[i]);
                out.writeInt(types[i]);
            }
            String[] merges = file.strings("tokenizer.ggml.merges");
            out.writeInt(merges.length);
            for (String merge : merges) writeText(out, merge);
        }
    }

    private static void writeText(DataOutputStream out, String text) throws Exception {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        out.writeInt(bytes.length);
        out.write(bytes);
    }
}
