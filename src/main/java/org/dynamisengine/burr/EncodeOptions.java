package org.dynamisengine.burr;

/** A requested BOS is inserted even if the input begins with an explicitly recognized BOS. */
public record EncodeOptions(boolean addBos, boolean parseSpecial) {
    public static final EncodeOptions RAW = new EncodeOptions(true, false);
}
