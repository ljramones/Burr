package org.dynamisengine.burr;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.PriorityQueue;
import java.util.Set;
import java.util.regex.Matcher;

import static org.dynamisengine.burr.TokenizerFailure.Code.*;
import static org.dynamisengine.burr.TokenizerFailure.Unit.*;

/**
 * Byte-level BPE for the families in {@link Profile}, copying llama.cpp b12977 (llama-vocab.cpp and unicode.cpp): its
 * special tokens, its splitting and its merge loop. It is the correct path for every family it serves, and the reference
 * that a faster path for a family must match.
 */
final class GeneralEncoder {
    static final int NORMAL = 1, UNKNOWN = 2, CONTROL = 3, USER_DEFINED = 4, UNUSED = 5;

    final Profile profile;
    final String[] tokens;
    /** Token types after llama.cpp's own changes by name. */
    final int[] types;
    final Map<String, Integer> ids;
    final Set<Integer> endOfGeneration = new HashSet<>();
    private final int[] byteIds = new int[256];
    private final Map<Long, Integer> ranks;
    private final int[] merged;
    /** Control, unknown and user-defined tokens, longest first. */
    private final int[] specials;
    private final byte[][] specialText;

    private static final char[] BYTE_CHARS = new char[256];
    static {
        int extra = 256;
        for (int b = 0; b < 256; b++) {
            boolean printed = (b >= 33 && b <= 126) || (b >= 161 && b <= 172) || b >= 174;
            BYTE_CHARS[b] = (char) (printed ? b : extra++);
        }
    }

    // llama.cpp, "auto-detect special tokens by text": a group with a key applies only when the file does not name that
    // token itself; Burr's definitions never do. The last group applies always.
    private static final String[][] NAMED = {
            {"eot", "<|eot_id|>", "<|im_end|>", "<|end|>", "<end_of_turn>", "<|endoftext|>", "<|end_of_text|>", "<EOT>",
                    "_<EOT>", "[EOT]", "<｜end▁of▁sentence｜>", "<end_of_utterance>"},
            {"eom", "<|eom_id|>"},
            {"fim_pre", "<|fim_prefix|>", "<fim-prefix>", "<fim_prefix>", "<｜fim▁begin｜>", "<PRE>",
                    "▁<PRE>", "<|code_prefix|>", "<|prefix|>", "<|plamo:fim_prefix|>"},
            {"fim_suf", "<|fim_suffix|>", "<fim-suffix>", "<fim_suffix>", "<｜fim▁hole｜>", "<SUF>",
                    "▁<SUF>", "<|code_suffix|>", "<|suffix|>", "<|plamo:fim_suffix|>"},
            {"fim_mid", "<|fim_middle|>", "<fim-middle>", "<fim_middle>", "<｜fim▁end｜>", "<MID>",
                    "▁<MID>", "<|code_middle|>", "<|middle|>", "<|plamo:fim_middle|>"},
            {"fim_pad", "<|fim_pad|>", "<fim-pad>", "<fim_pad>", "<PAD>", "[PAD]"},
            {"fim_rep", "<|fim_repo|>", "<|repo_name|>", "<fim-repo>", "<REPO>", "<reponame>"},
            {"fim_sep", "<|file_sep|>", "<|plamo:file_separator|>"},
            {null, "<|eot_id|>", "<|eot|>", "<|im_end|>", "<|end|>", "<|return|>", "<|call|>", "<|flush|>", "<|calls|>",
                    "<end_of_turn>", "<|endoftext|>", "</s>", "<|eom_id|>", "<EOT>", "_<EOT>", "[EOT]", "[EOS]",
                    "<|end_of_text|>", "<end_of_utterance>", "<eos>", "<turn|>", "<|tool_response>",
                    "<｜end▁of▁sentence｜>", "[e~[", "<|ifm|im_end|>"}};

    GeneralEncoder(Profile profile, String[] tokens, int[] givenTypes, String[] merges, int eos) {
        this.profile = profile;
        this.tokens = tokens;
        types = givenTypes.clone();
        ids = HashMap.newHashMap(tokens.length);
        for (int i = 0; i < tokens.length; i++) {
            if (ids.put(tokens[i], i) != null) throw new InvalidArgument(INVALID_DEFINITION, TOKEN_INDEX, i, "Duplicate vocabulary piece");
            if (types[i] < NORMAL || types[i] > UNUSED) throw new InvalidArgument(UNSUPPORTED_RULE, TOKEN_INDEX, i, "Unsupported token type");
            if (types[i] == NORMAL) {
                for (int j = 0; j < tokens[i].length(); j++) {
                    if (byteOf(tokens[i].charAt(j)) < 0) throw new InvalidArgument(INVALID_DEFINITION, TOKEN_INDEX, i, "Malformed byte-level token");
                }
            }
        }
        if (eos >= 0) endOfGeneration.add(eos);
        for (String[] group : NAMED) {
            var present = new ArrayList<Integer>();
            for (int k = 1; k < group.length; k++) {
                Integer id = ids.get(group[k]);
                if (id != null) present.add(id);
            }
            boolean ends = group[0] == null || List.of("eot", "eom", "fim_pad", "fim_rep", "fim_sep").contains(group[0]);
            // Every name of the eot group is also in the last group, so only the other keyed groups can differ.
            boolean keyed = group[0] != null && !group[0].equals("eot");
            if (keyed && present.size() > 1 && (ends || present.stream().anyMatch(id -> types[id] != CONTROL))) {
                // llama.cpp takes whichever spelling it meets first in a hash map, which cannot be reproduced.
                throw new InvalidArgument(UNSUPPORTED_RULE, TOKEN_INDEX, present.get(1), "Two special token spellings of one kind");
            }
            for (int id : present) {
                types[id] = CONTROL;
                if (ends) endOfGeneration.add(id);
            }
        }
        for (String name : List.of("<|channel|>", "<|message|>", "<|start|>", "<|constrain|>")) {
            Integer id = ids.get(name);
            if (id != null) types[id] = USER_DEFINED;
        }
        Integer end = ids.get("<|end|>"), slashS = ids.get("</s>");
        if (end != null && endOfGeneration.contains(end)
                && ((ids.containsKey("<|return|>") && ids.containsKey("<|call|>"))
                    || (ids.containsKey("<|calls|>") && ids.containsKey("<|flush|>")))) {
            endOfGeneration.remove(end);
            types[end] = USER_DEFINED;
        }
        Integer plamoEnd = ids.get("<|plamo:eos|>");
        if (slashS != null && endOfGeneration.contains(slashS) && (ids.containsKey("<rfl:parameter name=\"")
                || ids.containsKey("<|tool_response>") || (plamoEnd != null && endOfGeneration.contains(plamoEnd)))) {
            endOfGeneration.remove(slashS);
            types[slashS] = NORMAL;
        }
        for (int b = 0; b < 256; b++) {
            Integer id = ids.get(String.valueOf(BYTE_CHARS[b]));
            byteIds[b] = id != null && types[id] == NORMAL ? id : -1;
        }
        ranks = HashMap.newHashMap(merges.length);
        merged = new int[merges.length];
        for (int rank = 0; rank < merges.length; rank++) {
            String rule = merges[rank];
            int space = rule.indexOf(' ', 1);
            if (space < 0 || space == rule.length() - 1) throw new InvalidArgument(INVALID_DEFINITION, MERGE_RANK, rank, "Malformed merge");
            Integer a = normal(rule.substring(0, space)), b = normal(rule.substring(space + 1)), ab = normal(rule.substring(0, space) + rule.substring(space + 1));
            if (a == null || b == null || ab == null) throw new InvalidArgument(INVALID_DEFINITION, MERGE_RANK, rank, "Unresolved byte-level vocabulary component");
            if (ranks.putIfAbsent(pair(a, b), rank) != null) throw new InvalidArgument(INVALID_DEFINITION, MERGE_RANK, rank, "Duplicate merge");
            merged[rank] = ab;
        }
        var special = new ArrayList<Integer>();
        for (int i = 0; i < tokens.length; i++) if (types[i] == CONTROL || types[i] == UNKNOWN || types[i] == USER_DEFINED) special.add(i);
        special.sort((x, y) -> {
            int length = Integer.compare(tokens[y].getBytes(StandardCharsets.UTF_8).length, tokens[x].getBytes(StandardCharsets.UTF_8).length);
            return length != 0 ? length : Integer.compare(x, y);
        });
        specials = special.stream().mapToInt(Integer::intValue).toArray();
        specialText = new byte[specials.length][];
        for (int i = 0; i < specials.length; i++) specialText[i] = tokens[specials[i]].getBytes(StandardCharsets.UTF_8);
    }

    private Integer normal(String text) {
        Integer id = ids.get(text);
        return id != null && types[id] == NORMAL ? id : null;
    }

    static int byteOf(char c) {
        if (c < 256 && BYTE_CHARS[c] == c) return c;
        if (c >= 256 && c < 512) for (int b = 0; b < 256; b++) if (BYTE_CHARS[b] == c) return b;
        return -1;
    }

    /** Raw bytes of a token, as llama.cpp's token_to_piece gives them for a byte-level vocabulary. */
    byte[] tokenBytes(int token, boolean renderSpecial) {
        return switch (types[token]) {
            case CONTROL, UNKNOWN -> renderSpecial ? tokens[token].getBytes(StandardCharsets.UTF_8) : new byte[0];
            case USER_DEFINED -> tokens[token].getBytes(StandardCharsets.UTF_8);
            case NORMAL -> {
                String piece = tokens[token];
                byte[] bytes = new byte[piece.length()];
                for (int j = 0; j < bytes.length; j++) bytes[j] = (byte) byteOf(piece.charAt(j));
                yield bytes;
            }
            default -> new byte[0];
        };
    }

    int[] encode(String text, int bos, EncodeOptions options) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (Character.isHighSurrogate(c) && i + 1 < text.length() && Character.isLowSurrogate(text.charAt(i + 1))) i++;
            else if (Character.isSurrogate(c)) throw new InvalidArgument(MALFORMED_INPUT, UTF16_INDEX, i, "Unpaired UTF-16 surrogate");
        }
        var out = new IntList(text.length() / 3 + 16);
        if (options.addBos()) out.add(bos);
        // Fragments as [start, end, token]: a token of -1 is ordinary text.
        var fragments = new ArrayList<int[]>();
        if (!text.isEmpty()) fragments.add(new int[] {0, text.length(), -1});
        for (int s = 0; s < specials.length; s++) {
            int id = specials[s];
            if (!options.parseSpecial() && types[id] != USER_DEFINED) continue;
            String name = tokens[id];
            var next = new ArrayList<int[]>(fragments.size() + 4);
            for (int[] f : fragments) {
                if (f[2] >= 0) { next.add(f); continue; }
                int from = f[0], at;
                while ((at = text.indexOf(name, from, f[1])) >= 0) {
                    if (at > from) next.add(new int[] {from, at, -1});
                    next.add(new int[] {at, at + name.length(), id});
                    from = at + name.length();
                }
                if (from < f[1]) next.add(new int[] {from, f[1], -1});
            }
            fragments = next;
        }
        for (int[] f : fragments) {
            if (f[2] >= 0) out.add(f[2]);
            else ordinary(text, f[0], f[1], options.skipMissingBytes(), out);
        }
        return out.toArray();
    }

    /** Split as llama.cpp's unicode_regex_split, then merge each word. */
    private void ordinary(String text, int first, int last, boolean skipMissing, IntList out) {
        String part = text.substring(first, last);
        int[] cps = part.codePoints().toArray();
        int[] charAt = new int[cps.length + 1];
        char[] standIn = new char[cps.length];
        var wide = new StringBuilder(part.length());
        int[] wideAt = new int[cps.length + 1];
        for (int i = 0, at = 0; i < cps.length; i++) {
            charAt[i] = first + at;
            at += Character.charCount(cps[i]);
            standIn[i] = Profile.standIn(cps[i]);
            wideAt[i] = wide.length();
            if (standIn[i] == '\u000B' && cps[i] >= 128) wide.append('\u000B'); else wide.appendCodePoint(cps[i]);
        }
        charAt[cps.length] = last;
        wideAt[cps.length] = wide.length();
        CharSequence classes = new String(standIn);
        int[] offsets = {cps.length};
        int count = 1;
        for (Profile.Rule rule : profile.compiled) {
            CharSequence subject = rule.classes() ? classes : wide;
            Matcher m = rule.pattern().matcher(subject);
            int[] next = new int[Math.max(16, count * 2)];
            int size = 0, start = 0;
            for (int o = 0; o < count; o++) {
                int length = offsets[o];
                int from = rule.classes() ? start : wideAt[start], to = rule.classes() ? start + length : wideAt[start + length];
                m.region(from, to);
                int done = 0;
                while (m.find()) {
                    int ms = codePoint(rule.classes(), wideAt, m.start()) - start, me = codePoint(rule.classes(), wideAt, m.end()) - start;
                    if (size + 2 > next.length) next = Arrays.copyOf(next, next.length * 2);
                    if (ms > done) next[size++] = ms - done;
                    next[size++] = me - ms;
                    done = me;
                }
                if (done < length) {
                    if (size + 1 > next.length) next = Arrays.copyOf(next, next.length * 2);
                    next[size++] = length - done;
                }
                start += length;
            }
            offsets = next;
            count = size;
        }
        for (int o = 0, start = 0; o < count; start += offsets[o++]) {
            if (offsets[o] > 0) word(cps, start, start + offsets[o], charAt, skipMissing, out);
        }
    }

    private static int codePoint(boolean classes, int[] wideAt, int index) {
        if (classes) return index;
        int i = Arrays.binarySearch(wideAt, index);
        return i >= 0 ? i : -i - 1;
    }

    private void word(int[] cps, int first, int last, int[] charAt, boolean skipMissing, IntList out) {
        byte[] bytes = new String(cps, first, last - first).getBytes(StandardCharsets.UTF_8);
        int n = bytes.length;
        if (profile.wholeWords) {
            char[] glyphs = new char[n];
            for (int i = 0; i < n; i++) glyphs[i] = BYTE_CHARS[bytes[i] & 255];
            Integer whole = ids.get(new String(glyphs));
            if (whole != null) { out.add(whole); return; }
        }
        int[] symbol = new int[n], previous = new int[n], next = new int[n];
        for (int i = 0; i < n; i++) {
            symbol[i] = byteIds[bytes[i] & 255];
            previous[i] = i - 1;
            next[i] = i == n - 1 ? -1 : i + 1;
        }
        var queue = new PriorityQueue<long[]>((a, b) -> a[0] != b[0] ? Long.compare(a[0], b[0]) : Long.compare(a[1], b[1]));
        for (int i = 0; i < n - 1; i++) offer(i, i + 1, symbol, queue);
        while (!queue.isEmpty()) {
            long[] m = queue.poll();
            int l = (int) m[1], r = (int) m[2];
            if (next[l] != r || symbol[l] != (int) m[3] || symbol[r] != (int) m[4]) continue;
            symbol[l] = merged[(int) m[0]];
            symbol[r] = -2;
            next[l] = next[r];
            if (next[l] >= 0) previous[next[l]] = l;
            offer(previous[l], l, symbol, queue);
            offer(l, next[l], symbol, queue);
        }
        for (int i = 0; i >= 0; i = next[i]) {
            if (symbol[i] >= 0) { out.add(symbol[i]); continue; }
            if (skipMissing) continue;
            int cp = first, seen = 0;
            while (seen + utf8Length(cps[cp]) <= i) seen += utf8Length(cps[cp++]);
            throw new InvalidArgument(UNREPRESENTABLE_INPUT, UTF16_INDEX, charAt[cp], "The vocabulary has no token for byte 0x"
                    + Integer.toHexString(bytes[i] & 255));
        }
    }

    private static int utf8Length(int cp) { return cp < 0x80 ? 1 : cp < 0x800 ? 2 : cp < 0x10000 ? 3 : 4; }

    private void offer(int left, int right, int[] symbol, PriorityQueue<long[]> queue) {
        if (left < 0 || right < 0 || symbol[left] < 0 || symbol[right] < 0) return;
        Integer rank = ranks.get(pair(symbol[left], symbol[right]));
        if (rank != null) queue.add(new long[] {rank, left, right, symbol[left], symbol[right]});
    }

    private static long pair(int left, int right) { return (long) left << 32 | Integer.toUnsignedLong(right); }

    private static final class IntList {
        int[] items;
        int size;
        IntList(int capacity) { items = new int[Math.max(capacity, 16)]; }
        void add(int value) {
            if (size == items.length) items = Arrays.copyOf(items, size * 2);
            items[size++] = value;
        }
        int[] toArray() { return Arrays.copyOf(items, size); }
    }
}
