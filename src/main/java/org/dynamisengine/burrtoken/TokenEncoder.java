package org.dynamisengine.burrtoken;

import static org.dynamisengine.burrtoken.TokenizerFailure.Code.INCOMPATIBLE_OPTIONS;

/**
 * An encoder that remembers words between calls, for work that encodes many texts. It returns the same IDs as
 * {@link Tokenizer#encode}. Create it with {@link Tokenizer#newEncoder()} and use it from one thread at a time.
 *
 * <p><b>It holds text.</b> It keeps recent words, and its buffers keep the last text, until {@link #clear} or until the
 * encoder is discarded. Give each user or session its own, or clear it before the next one. An encoder kept in a
 * thread-local does not separate users.
 */
public final class TokenEncoder {
    private final Tokenizer tokenizer;
    private final PackedEncoder encoder;

    TokenEncoder(Tokenizer tokenizer, PackedEncoder.Vocabulary vocabulary, WordTable words, boolean vector) {
        if (words != null && words.vocabulary != vocabulary) {
            throw new InvalidArgument(INCOMPATIBLE_OPTIONS, "Word table belongs to another tokenizer");
        }
        this.tokenizer = tokenizer;
        encoder = vocabulary == null ? null
                : new PackedEncoder(vocabulary, words, PackedEncoder.MOST_RECENT_BITS, vector);
    }

    /** Encode as {@link Tokenizer#encode} does. The caller owns the result. */
    public int[] encode(String text, EncodeOptions options) { return tokenizer.encode(encoder, text, options); }

    /** Forget this encoder's words and wipe its buffers. A shared {@link WordTable} keeps its own. */
    public void clear() { if (encoder != null) encoder.clear(); }
}
