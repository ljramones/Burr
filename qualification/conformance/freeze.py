"""Convert the pinned native rows into portable expectations for the public synthetic cases."""
import argparse
import csv
import hashlib
from pathlib import Path
import struct

ROWS_SHA256 = "31999faaa9ec3335ccf08dc7a710fd5a95282ecd9b81e182dbbf471eb315bde9"


def expected_rows(oracle):
    if hashlib.sha256(oracle.read_bytes()).hexdigest() != ROWS_SHA256:
        raise ValueError("Native rows differ from the pinned independent reference")
    lines = []
    with oracle.open(encoding="utf-8", newline="") as rows:
        for row in csv.DictReader(rows, delimiter="\t"):
            ids = [int(n) for n in row["ids"].split(",") if n]
            encoded = b"".join(struct.pack("<i", n) for n in ids)
            digests = [hashlib.sha256(data).hexdigest() for data in
                       (encoded, bytes.fromhex(row["decoded_hidden"]), bytes.fromhex(row["decoded_visible"]))]
            lines.append("\t".join([row["case"], row["add_bos"], row["parse_special"], str(len(ids)), *digests]))
    return ("\n".join(lines) + "\n").encode()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("oracle", type=Path)
    parser.add_argument("output", type=Path)
    args = parser.parse_args()
    args.output.write_bytes(expected_rows(args.oracle))
