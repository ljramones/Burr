package org.dynamisengine.burr;

import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.security.DigestOutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Map;
import static org.dynamisengine.burr.TokenizerFailure.Code.*;

/** Caller-supplied model data. Instances snapshot all ordered arrays at construction. */
public final class TokenizerDefinition {
    public static final String PROFILE = "gpt2/llama-bpe";
    public static final String SCHEMA = "burr.llama31-bpe.v1";
    private static final int VOCABULARY_SIZE = 128_256;
    private static final int MAX_MERGES = 1_000_000;
    private static final int MAX_ENTRY_CHARS = 4096;
    private static final long MAX_TOTAL_CHARS = 64L * 1024 * 1024;
    private static final Map<String, Boolean> FLAGS = Map.of(
            "add_bos_token", true, "clean_spaces", true, "add_eos_token", false,
            "add_sep_token", false, "add_space_prefix", false, "remove_extra_whitespaces", false,
            "normalizer.nfc", false, "normalizer.lowercase", false, "normalizer.strip_accents", false);

    private final String[] vocabulary;
    private final int[] tokenTypes;
    private final String[] merges;
    private final int bos;
    private final int eos;

    /**
     * Flags are tokenizer setting names without the tokenizer.ggml prefix.
     * Omitted flags take the defaults of the qualified profile.
     */
    public TokenizerDefinition(String model, String preTokenizer, Map<String, Boolean> flags,
                               String[] vocabulary, int[] tokenTypes, String[] merges, int bos, int eos) {
        if (!"gpt2".equals(model) || !"llama-bpe".equals(preTokenizer)) {
            throw new InvalidArgument(UNSUPPORTED_RULE, "Unsupported tokenizer profile");
        }
        if (flags == null || vocabulary == null || tokenTypes == null || merges == null) {
            throw new InvalidArgument(INVALID_DEFINITION, "Missing definition data");
        }
        for (var flag : flags.entrySet()) {
            if (flag.getKey() == null || flag.getValue() == null || !flag.getValue().equals(FLAGS.get(flag.getKey()))) {
                throw new InvalidArgument(UNSUPPORTED_RULE, "Unsupported tokenizer setting");
            }
        }
        if (vocabulary.length != VOCABULARY_SIZE || tokenTypes.length != VOCABULARY_SIZE) {
            throw new InvalidArgument(INVALID_DEFINITION, "Invalid definition dimensions");
        }
        if (merges.length > MAX_MERGES) {
            throw new InvalidArgument(LIMIT_EXCEEDED, "Too many merge rules");
        }
        this.vocabulary = vocabulary.clone();
        this.tokenTypes = tokenTypes.clone();
        this.merges = merges.clone();
        this.bos = bos;
        this.eos = eos;
        long count = validateText(this.vocabulary, 0, TokenizerFailure.Unit.TOKEN_INDEX);
        validateText(this.merges, count, TokenizerFailure.Unit.MERGE_RANK);
    }

    private static long validateText(String[] entries, long total, TokenizerFailure.Unit unit) {
        for (int index = 0; index < entries.length; index++) {
            String entry = entries[index];
            if (entry == null || entry.isEmpty()) {
                throw new InvalidArgument(INVALID_DEFINITION, unit, index, "Missing definition entry");
            }
            total += entry.length();
            if (entry.length() > MAX_ENTRY_CHARS || total > MAX_TOTAL_CHARS) {
                throw new InvalidArgument(LIMIT_EXCEEDED, unit, index, "Definition exceeds text limit");
            }
            for (int i = 0; i < entry.length(); i++) {
                if (Character.isSurrogate(entry.charAt(i))) {
                    if (!Character.isHighSurrogate(entry.charAt(i)) || ++i == entry.length()
                            || !Character.isLowSurrogate(entry.charAt(i))) {
                        throw new InvalidArgument(INVALID_DEFINITION, unit, index, "Malformed UTF-16 in definition");
                    }
                }
            }
        }
        return total;
    }

    String[] vocabulary() { return vocabulary.clone(); }
    int[] tokenTypes() { return tokenTypes.clone(); }
    String[] merges() { return merges.clone(); }
    int bos() { return bos; }
    int eos() { return eos; }

    String identity() {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            try (var out = new DataOutputStream(new DigestOutputStream(OutputStream.nullOutputStream(), digest))) {
                writeText(out, SCHEMA);
                out.writeInt(bos);
                out.writeInt(eos);
                Llama3CharacterClasses.writeTransitions(out);
                out.writeInt(vocabulary.length);
                for (int i = 0; i < vocabulary.length; i++) {
                    writeText(out, vocabulary[i]);
                    out.writeInt(tokenTypes[i]);
                }
                out.writeInt(merges.length);
                for (String merge : merges) writeText(out, merge);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (IOException | NoSuchAlgorithmException e) {
            throw new IllegalStateException("Cannot compute tokenizer identity", e);
        }
    }

    private static void writeText(DataOutputStream out, String text) throws IOException {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        out.writeInt(bytes.length);
        out.write(bytes);
    }
}
