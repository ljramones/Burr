"""Independent canonical records for the checkpoint and four controlled changes to its effective rules."""
import hashlib
import struct

DOMAIN = b"burr.llama31-bpe.v1"


def vectors(definition, transitions):
    # The test-only exporter writes big-endian length-prefixed UTF-8. Retain exactly the
    # serialized vocabulary entry (including type) or merge at each ordered position.
    view = memoryview(definition)
    offset = 8  # Explicit BOS and EOS IDs.
    def entries(type_bytes):
        nonlocal offset
        count, = struct.unpack_from(">I", view, offset)
        offset += 4
        result = []
        for _ in range(count):
            size, = struct.unpack_from(">I", view, offset)
            end = offset + 4 + size + type_bytes
            if end > len(view):
                raise ValueError("Truncated exported entry")
            result.append(view[offset:end])
            offset = end
        return result

    tokens = entries(4)
    merges = entries(0)
    if offset != len(view):
        raise ValueError("Unexpected trailing definition data")

    def identity(table):
        h = hashlib.sha256(struct.pack(">I", len(DOMAIN)) + DOMAIN + definition[:8])
        for group in ([struct.pack(">I", v) for v in table], tokens, merges):
            h.update(struct.pack(">I", len(group)))
            for entry in group:
                h.update(entry)
        return DOMAIN.decode() + ":" + h.hexdigest()

    result = {"qualified": identity(transitions)}
    for label, group, a, b in (("swapped_ids", tokens, 0, 1), ("swapped_controls", tokens, 128002, 128003),
                               ("swapped_ranks", merges, 0, 1)):
        group[a], group[b] = group[b], group[a]
        result[label] = identity(transitions)
        group[a], group[b] = group[b], group[a]
    changed = transitions.copy()
    changed[changed.index(194)] = 193  # ASCII digits, number to letter, keeping the original range start.
    result["altered_range"] = identity(changed)
    return result
