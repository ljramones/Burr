package org.dynamisengine.burr;

import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;

import static org.dynamisengine.burr.Llama3CharacterClasses.*;

/** Research encoder. Confine each instance and its scratch space to one worker. */
public final class E2Encoder {
    public enum Mode { REFERENCE, SCALAR, VECTOR }

    private static final int MAX_RETAINED = 256 * 1024;
    private static final int[] ASCII = new int[128];
    static {
        Arrays.setAll(ASCII, Llama3CharacterClasses::of);
    }

    private final Tokenizer reference;
    private final Tables tables;
    private final Mode mode;
    private final Scratch scratch = new Scratch();
    private long vectorPoints;
    private long scalarPoints;
    private long referenceCalls;

    public E2Encoder(TokenizerDefinition definition, String expectedId, Mode mode) {
        this.mode = java.util.Objects.requireNonNull(mode);
        reference = Tokenizer.prepare(definition, expectedId);
        if (mode == Mode.VECTOR && ModuleLayer.boot().findModule("jdk.incubator.vector").isEmpty()) {
            throw new IllegalStateException("Vector trial requires --add-modules jdk.incubator.vector");
        }
        tables = mode == Mode.REFERENCE ? null : new Tables(definition, reference);
    }

    public Tokenizer reference() {
        return reference;
    }

    /** Record deltas outside each interval so a fallback cannot be credited as SIMD work. */
    public record Coverage(int lanes, long vectorPoints, long scalarPoints, long referenceCalls,
                           long retainedScratchBytes) {}

    public Coverage coverage() {
        int lanes = mode == Mode.VECTOR ? VectorClasses.lanes() : 0;
        return new Coverage(lanes, vectorPoints, scalarPoints, referenceCalls, scratch.payloadBytes());
    }

    public int[] encode(String text, EncodeOptions options) {
        if (mode == Mode.REFERENCE || text == null || options == null || options.parseSpecial()) {
            referenceCalls++;
            return reference.encode(text, options);
        }
        byte[] input = text.getBytes(StandardCharsets.UTF_8);
        Scratch work = input.length > MAX_RETAINED ? new Scratch() : scratch;
        work.prepare(text.length(), input.length);
        int count = 0;
        for (int i = 0; i < text.length();) {
            int cp = text.codePointAt(i);
            if (cp >= 0xd800 && cp <= 0xdfff) {
                referenceCalls++;
                return reference.encode(text, options);
            }
            work.points[count++] = cp;
            i += Character.charCount(cp);
        }
        int accelerated = 0;
        if (mode == Mode.VECTOR) {
            accelerated = VectorClasses.classify(work.points, work.kinds, count);
        } else {
            classifyScalar(work.points, work.kinds, 0, count);
        }
        vectorPoints += accelerated;
        scalarPoints += count - accelerated;
        if (options.addBos()) work.output[work.size++] = reference.bosTokenId();
        int offset = 0;
        for (int i = 0; i < count;) {
            int end = pieceEnd(work.points, work.kinds, i, count);
            int start = offset;
            while (i < end) {
                int cp = work.points[i++];
                if (cp < 0x80) offset++;
                else if (cp < 0x800) offset += 2;
                else if (cp < 0x10000) offset += 3;
                else offset += 4;
            }
            int exact = tables.lookup(input, start, offset);
            if (exact >= 0) work.output[work.size++] = exact;
            else work.merge(tables, input, start, offset);
        }
        return Arrays.copyOf(work.output, work.size);
    }

    static void classifyScalar(int[] points, int[] kinds, int start, int end) {
        for (int i = start; i < end; i++) {
            int cp = points[i];
            kinds[i] = cp < ASCII.length ? ASCII[cp] : Llama3CharacterClasses.of(cp);
        }
    }

    // Same boundary rules as Tokenizer.pieceEnd. Keep a single stream across SIMD and scalar spans.
    private static int pieceEnd(int[] cp, int[] kind, int start, int n) {
        int end = start + 1;
        if (cp[start] == '\'' && end < n) {
            int first = cp[end] | 32;
            if (first == 's' || first == 't' || first == 'm' || first == 'd') return end + 1;
            if (end + 1 < n) {
                int second = cp[end + 1] | 32;
                if ((first == 'r' && second == 'e') || (first == 'v' && second == 'e')
                        || (first == 'l' && second == 'l')) return end + 2;
            }
        }
        if (kind[start] == LETTER || (kind[start] != NUMBER && cp[start] != '\n'
                && cp[start] != '\r' && end < n && kind[end] == LETTER)) {
            while (end < n && kind[end] == LETTER) end++;
            return end;
        }
        if (kind[start] == NUMBER) {
            while (end < n && end - start < 3 && kind[end] == NUMBER) end++;
            return end;
        }
        if (kind[start] == OTHER || (cp[start] == ' ' && end < n && kind[end] == OTHER)) {
            while (end < n && kind[end] == OTHER) end++;
            while (end < n && (cp[end] == '\r' || cp[end] == '\n')) end++;
            return end;
        }
        int lastBreak = -1;
        end = start;
        while (end < n && kind[end] == SPACE) {
            if (cp[end] == '\r' || cp[end] == '\n') lastBreak = end + 1;
            end++;
        }
        if (lastBreak >= 0) return lastBreak;
        return end < n && end > start + 1 ? end - 1 : end;
    }

    /** Immutable byte-piece and pair indexes. Build using the validated definition outside the timer. */
    private static final class Tables {
        final int[] single = new int[256];
        final byte[][] pieces;
        final int[] slots;
        final long[] keys;
        final int[] ranks;
        final int[] targets;

        Tables(TokenizerDefinition definition, Tokenizer reference) {
            String[] vocabulary = definition.vocabulary();
            String[] merges = definition.merges();
            pieces = new byte[vocabulary.length][];
            slots = new int[Integer.highestOneBit(vocabulary.length) << 2];
            Arrays.fill(slots, -1);
            var ids = HashMap.<String, Integer>newHashMap(vocabulary.length);
            for (int id = 0; id < vocabulary.length; id++) {
                byte[] bytes = reference.tokenBytes(id, false);
                if (bytes.length == 0) continue;
                ids.put(vocabulary[id], id);
                if (bytes.length == 1) single[bytes[0] & 255] = id;
                pieces[id] = bytes;
                int slot = pieceSlot(bytes, 0, bytes.length);
                while (slots[slot] >= 0) slot = (slot + 1) & (slots.length - 1);
                slots[slot] = id;
            }
            keys = new long[Integer.highestOneBit(Math.max(1, merges.length)) << 2];
            ranks = new int[keys.length];
            Arrays.fill(ranks, -1);
            targets = new int[merges.length];
            for (int rank = 0; rank < merges.length; rank++) {
                String rule = merges[rank];
                int split = rule.indexOf(' ');
                String left = rule.substring(0, split);
                String right = rule.substring(split + 1);
                long key = pair(ids.get(left), ids.get(right));
                int slot = pairSlot(key);
                keys[slot] = key;
                ranks[slot] = rank;
                targets[rank] = ids.get(left + right);
            }
        }

        private int pieceSlot(byte[] bytes, int start, int end) {
            int hash = 1;
            for (int i = start; i < end; i++) hash = 31 * hash + bytes[i];
            return (hash ^ (hash >>> 16)) & (slots.length - 1);
        }

        int lookup(byte[] bytes, int start, int end) {
            if (end == start + 1) return single[bytes[start] & 255];
            int slot = pieceSlot(bytes, start, end);
            while (slots[slot] >= 0) {
                int id = slots[slot];
                byte[] piece = pieces[id];
                if (Arrays.equals(bytes, start, end, piece, 0, piece.length)) return id;
                slot = (slot + 1) & (slots.length - 1);
            }
            return -1;
        }

        static long pair(int left, int right) {
            return ((long) left << 32) | Integer.toUnsignedLong(right);
        }

        int pairSlot(long key) {
            long mixed = (key ^ (key >>> 23)) * 0x9e3779b97f4a7c15L;
            int slot = (int) (mixed >>> 32) & (keys.length - 1);
            while (ranks[slot] >= 0 && keys[slot] != key) slot = (slot + 1) & (keys.length - 1);
            return slot;
        }
    }

    private static final class Scratch {
        int[] output = new int[0], kinds = new int[0], points = new int[0];
        int[] ids = new int[0], previous = new int[0], next = new int[0];
        long[] heap = new long[0];
        int size, queued;

        long payloadBytes() {
            long ints = (long) output.length + points.length + kinds.length
                    + ids.length + previous.length + next.length;
            return ints * Integer.BYTES + (long) heap.length * Long.BYTES;
        }

        void prepare(int chars, int bytes) {
            size = 0;
            if (output.length <= bytes) output = new int[Math.addExact(bytes, 1)];
            if (kinds.length < chars) {
                points = new int[chars];
                kinds = new int[chars];
            }
        }

        void merge(Tables tables, byte[] bytes, int start, int end) {
            int n = end - start;
            if (ids.length < n) {
                previous = new int[n];
                next = new int[n];
                ids = new int[n];
            }
            queued = 0;
            for (int i = 0; i < n; i++) {
                ids[i] = tables.single[bytes[start + i] & 255];
                previous[i] = i - 1;
                next[i] = i + 1;
            }
            next[n - 1] = -1;
            for (int left = 0; left < n - 1; left++) offer(tables, left);
            while (queued > 0) {
                long entry = removeMin();
                int rank = (int) (entry >>> 32);
                int left = (int) entry;
                int right = next[left];
                // Each rank identifies exactly one pair. Adjacent merges invalidate old entries.
                if (ids[left] < 0 || right < 0 || rank != rankAt(tables, left, right)) continue;
                ids[left] = tables.targets[rank];
                ids[right] = -1;
                next[left] = next[right];
                if (next[left] >= 0) previous[next[left]] = left;
                offer(tables, previous[left]);
                offer(tables, left);
            }
            for (int i = 0; i >= 0; i = next[i]) output[size++] = ids[i];
        }

        private int rankAt(Tables tables, int left, int right) {
            return tables.ranks[tables.pairSlot(Tables.pair(ids[left], ids[right]))];
        }

        private void offer(Tables tables, int left) {
            if (left < 0 || next[left] < 0) return;
            int rank = rankAt(tables, left, next[left]);
            if (rank < 0) return;
            // Natural long ordering preserves the reference's rank then leftmost tie break.
            long entry = ((long) rank << 32) | left;
            if (queued == heap.length) heap = Arrays.copyOf(heap, Math.max(16, Math.multiplyExact(2, queued)));
            int child = queued++;
            while (child > 0) {
                int parent = (child - 1) >>> 1;
                if (heap[parent] <= entry) break;
                heap[child] = heap[parent];
                child = parent;
            }
            heap[child] = entry;
        }

        private long removeMin() {
            long minimum = heap[0];
            long last = heap[--queued];
            int parent = 0;
            while (parent < queued / 2) {
                int child = 2 * parent + 1;
                if (child + 1 < queued && heap[child + 1] < heap[child]) child++;
                if (last <= heap[child]) break;
                heap[parent] = heap[child];
                parent = child;
            }
            heap[parent] = last;
            return minimum;
        }
    }
}
