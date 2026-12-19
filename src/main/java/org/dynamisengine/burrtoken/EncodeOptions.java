package org.dynamisengine.burrtoken;

/**
 * A requested BOS is inserted even if the input begins with an explicitly recognized BOS.
 *
 * <p>{@code skipMissingBytes} matters only for a vocabulary that lacks a token for some byte, such as SmolLM2's. Such
 * text is refused by default, so no text is lost unnoticed. When true, those bytes are dropped, as llama.cpp does.
 */
public record EncodeOptions(boolean addBos, boolean parseSpecial, boolean skipMissingBytes) {
    public static final EncodeOptions RAW = new EncodeOptions(true, false);

    public EncodeOptions(boolean addBos, boolean parseSpecial) {
        this(addBos, parseSpecial, false);
    }
}
