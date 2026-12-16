"""Compare a standalone Burr jar to a fresh pinned oracle using T0's verified inputs."""
import hashlib
import json
import os
from pathlib import Path
import struct
import subprocess
import sys
import platform

HERE = Path(__file__).resolve().parent
PACKAGE = "org.dynamisengine.nn.inference.llama31metal"


def qualify(work, model, oracle, jar, engine_cp):
    oracle = oracle.resolve()
    jar = jar.resolve()
    frozen = json.loads((HERE.parent / "t0/oracle-receipt.json").read_text())
    oracle_build = json.loads((oracle / "build-manifest.json").read_text())
    # The T0 verifier checks the tool digests, checkpoint, receipt and table first.
    subprocess.run(["javac", "--release", "25", "-cp", engine_cp, "-d", work, HERE / "ExportDefinition.java"], check=True)
    subprocess.run(["java", "-cp", engine_cp, PACKAGE + ".ExportDefinition", model, work / "definition.bin"], check=True)
    for name in ("oracle.cpp", "character_ranges.cpp", "cases.py"):
        portable = HERE.parent / "oracle" / name
        historical = work / "src/test/tokenizer" / name
        if portable.read_bytes() != historical.read_bytes():
            raise ValueError(f"Portable {name} differs from the T0 revision")
    subprocess.run([sys.executable, "-B", HERE.parent / "oracle/cases.py", work / "inputs"], check=True)
    with (work / "oracle.log").open("wb") as log:
        subprocess.run([oracle / "tools/tokenizer-oracle", model, work / "inputs", work], check=True, stderr=log)
    for path, expected in (("inputs", frozen["inputs_sha256"]), ("oracle.tsv", frozen["oracle_rows_sha256"]),
                           ("pieces0.bin", frozen["token_pieces_sha256"][0]), ("pieces1.bin", frozen["token_pieces_sha256"][1])):
        if hashlib.sha256((work / path).read_bytes()).hexdigest() != expected:
            raise ValueError(f"Fresh reference differs from the frozen {path}")

    schema = b"burr.llama31-bpe.v1"
    transitions = [int(line) for line in subprocess.check_output([oracle / "tools/character-ranges"]).splitlines()]
    definition = (work / "definition.bin").read_bytes()
    # Big-endian fields: domain, BOS/EOS, native transition table, vocabulary/types and ranked merges.
    identity = hashlib.sha256()
    identity.update(struct.pack(">I", len(schema)) + schema + definition[:8])
    identity.update(struct.pack(">I", len(transitions)))
    for value in transitions:
        identity.update(struct.pack(">I", value))
    identity.update(definition[8:])
    expected_id = schema.decode() + ":" + identity.hexdigest()
    pinned_id = json.loads((HERE / "identity-vector.json").read_text())["definition_id"]
    if expected_id != pinned_id:
        raise ValueError(f"Independent reference identity differs from the pinned vector: {expected_id}")
    classes = work / "standalone"
    classes.mkdir()
    subprocess.run(["javac", "--release", "25", "-cp", jar, "-d", classes, HERE / "ScalarParity.java"], check=True)
    subprocess.run(["java", "-cp", os.pathsep.join(map(str, (jar, classes))), "ScalarParity", work, expected_id, "0.1.0-SNAPSHOT"], check=True)
    return {"environment": {"java": subprocess.check_output(["java", "--version"], text=True).splitlines()[0],
                            "python": platform.python_version(), "machine": platform.machine()},
            "stream_comparisons": "every oracle row in both display modes; single-ID and seeded chunkings; all splits up to 16 IDs",
            "definition_id": expected_id, "jar_sha256": hashlib.sha256(jar.read_bytes()).hexdigest(),
            "oracle_commit": oracle_build["commit"], "oracle_rows_sha256": frozen["oracle_rows_sha256"],
            "encode_comparisons": 2660, "decode_comparisons": 5320, "pieces_per_mode": 128256,
            "ledger_lengths": [4224, 32896]}
