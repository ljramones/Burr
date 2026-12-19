package org.dynamisengine.burrtoken;

import java.lang.invoke.MethodHandles;
import java.lang.invoke.VarHandle;

/**
 * Words that any encoder of one tokenizer has met, with their IDs. Create it with {@link Tokenizer#newWordTable} and
 * give it to one {@link TokenEncoder} per worker, so no worker repeats another's merging.
 *
 * <p><b>It holds text.</b> Share it only within one trusted job, such as encoding a training corpus. Never share it
 * between users or sessions.
 *
 * <p>Any number of threads may use it at once without locks. A slot is claimed once, filled, then published by its last
 * word, and never changes again. The size is fixed. When a group of slots is full, its later words are merged each time.
 */
public final class WordTable {
    private static final VarHandle AT = MethodHandles.arrayElementVarHandle(long[].class);
    private static final long CLAIMED = -1;
    /** Bytes used for each short slot: 32 for itself and 8 for its share of the longer slots. */
    private static final int SLOT_BYTES = 40;
    static final int MOST_MEGABYTES = 1280;

    final PackedEncoder.Vocabulary vocabulary;
    /** Four slots to a group. Four longs each: 8 key bytes, 7 key bytes plus length, then packed IDs. */
    final long[] small;
    /** Two slots to a group for 16 to 31 bytes. Eight longs each: the key with its length, then packed IDs. */
    private final long[] middle;
    private final int smallShift, middleShift;

    WordTable(PackedEncoder.Vocabulary vocabulary, int megabytes) {
        if (megabytes < 1 || megabytes > MOST_MEGABYTES) {
            throw new IllegalArgumentException("Word table size must be 1 to " + MOST_MEGABYTES + " MB");
        }
        this.vocabulary = vocabulary;
        int bits = 63 - Long.numberOfLeadingZeros(((long) megabytes << 20) / SLOT_BYTES);
        small = new long[4 << bits];
        middle = new long[8 << bits - 3];
        smallShift = 64 - bits + 2;
        middleShift = 64 - bits + 3 + 1;
    }

    /** Memory held by the table, fixed when it is made. */
    public long bytes() { return 8L * (small.length + (long) middle.length); }

    /** Slot of a short word, or -1. */
    int find(long low, long high, long hash) {
        int slot = (int) (hash >>> smallShift) << 4;
        for (int end = slot + 16; slot < end; slot += 4) {
            long seen = (long) AT.getAcquire(small, slot + 1);
            if (seen == high && small[slot] == low) return slot;
            if (seen == 0) return -1;
        }
        return -1;
    }

    void add(long low, long high, long hash, long first, long second) {
        int slot = (int) (hash >>> smallShift) << 4;
        for (int end = slot + 16; slot < end; slot += 4) {
            if ((long) AT.getAcquire(small, slot + 1) == 0 && AT.compareAndSet(small, slot + 1, 0L, CLAIMED)) {
                small[slot] = low;
                small[slot + 2] = first;
                small[slot + 3] = second;
                AT.setRelease(small, slot + 1, high);
                return;
            }
        }
    }

    static long hash(long a, long b, long c, long d) {
        return ((a ^ Long.rotateLeft(b, 23)) * 0x9e3779b97f4a7c15L
                ^ (c ^ Long.rotateLeft(d, 29)) * 0xff51afd7ed558ccdL) * 0x9e3779b97f4a7c15L;
    }

    /** Copy the IDs of a longer word to {@code out} and return their count, or 0 if it is absent. */
    int copy(long a, long b, long c, long d, long hash, int[] out, int size) {
        int slot = (int) (hash >>> middleShift) << 4;
        for (int end = slot + 16; slot < end; slot += 8) {
            long seen = (long) AT.getAcquire(middle, slot + 3);
            if (seen == 0) return 0;
            if (seen == d && middle[slot] == a && middle[slot + 1] == b && middle[slot + 2] == c) {
                int count = (int) (middle[slot + 4] >>> 60);
                for (int k = 0; k < count; k++) {
                    out[size + k] = (int) (middle[slot + 4 + k / 3] >>> 20 * (k % 3)) & 0xfffff;
                }
                return count;
            }
        }
        return 0;
    }

    void add(long a, long b, long c, long d, long hash, int[] ids, int from, int count) {
        if (count > 12) return;
        int slot = (int) (hash >>> middleShift) << 4;
        for (int end = slot + 16; slot < end; slot += 8) {
            if ((long) AT.getAcquire(middle, slot + 3) == 0 && AT.compareAndSet(middle, slot + 3, 0L, CLAIMED)) {
                middle[slot] = a;
                middle[slot + 1] = b;
                middle[slot + 2] = c;
                for (int k = 0; k < count; k += 3) {
                    long packed = k == 0 ? (long) count << 60 : 0;
                    for (int j = 0; j < 3 && k + j < count; j++) packed |= (long) ids[from + k + j] << 20 * j;
                    middle[slot + 4 + k / 3] = packed;
                }
                AT.setRelease(middle, slot + 3, d);
                return;
            }
        }
    }
}
