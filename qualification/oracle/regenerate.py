"""Rebuild the vocabulary-only tools from pinned local sources and verify the native expectations."""
import argparse
import hashlib
import json
from pathlib import Path
import subprocess
import sys
from tempfile import TemporaryDirectory

HERE = Path(__file__).resolve().parent


def digest(path):
    with path.open("rb") as stream:
        return hashlib.file_digest(stream, "sha256").hexdigest()


def regenerate(args, work):
    receipt = json.loads(args.receipt.read_text())
    source = args.llama_source.resolve()
    head = subprocess.check_output(["git", "-C", source, "rev-parse", "HEAD"], text=True).strip()
    dirty = subprocess.check_output(["git", "-C", source, "status", "--porcelain", "--untracked-files=no"])
    if head != receipt["llama_cpp_commit"] or dirty:
        raise ValueError("Use the clean pinned llama.cpp source revision")
    if digest(args.model) != receipt["checkpoint_sha256"]:
        raise ValueError("Model digest differs from the pinned reference")
    lib = args.lib_dir.resolve()
    tools = ["clang++", "-std=c++17", "-O2", "-I" + str(source / "include"), "-I" + str(source / "ggml/include")]
    subprocess.run([*tools, HERE / "oracle.cpp", "-L" + str(lib), "-Wl,-rpath," + str(lib),
                    "-lllama", "-lggml", "-lggml-base", "-o", work / "oracle"], check=True)
    subprocess.run([*tools, "-I" + str(source / "src"), HERE / "character_ranges.cpp",
                    source / "src/unicode.cpp", source / "src/unicode-data.cpp", "-o", work / "ranges"], check=True)
    ranges = subprocess.check_output([work / "ranges"])
    if len(ranges.splitlines()) != receipt["character_class_transitions"]:
        raise ValueError("Native classifier transition count differs")
    subprocess.run([sys.executable, "-B", HERE / "cases.py", work / "inputs"], check=True)
    with (work / "native.log").open("wb") as log:
        subprocess.run([work / "oracle", args.model, work / "inputs", work], check=True, stderr=log)
    comparisons = {"inputs": receipt["inputs_sha256"], "oracle.tsv": receipt["oracle_rows_sha256"],
                   "pieces0.bin": receipt["token_pieces_sha256"][0], "pieces1.bin": receipt["token_pieces_sha256"][1]}
    for name, expected in comparisons.items():
        if digest(work / name) != expected:
            raise ValueError("Fresh native reference differs in " + name)
    if (work / "eog.txt").read_text().splitlines() != receipt["eog"]:
        raise ValueError("Unexpected EOG set")
    transition_digest = hashlib.sha256(ranges).hexdigest()
    if transition_digest != args.ranges_digest:
        raise ValueError("Native classifier transition values differ")
    print(json.dumps({"reference_commit": head, "oracle_rows": comparisons["oracle.tsv"],
                      "classifier_text_sha256": transition_digest, "regenerated": True}, indent=2))


if __name__ == "__main__":
    p = argparse.ArgumentParser(description=__doc__)
    for name in ("llama-source", "lib-dir", "model", "receipt"):
        p.add_argument("--" + name, type=Path, required=True)
    p.add_argument("--ranges-digest", required=True)
    with TemporaryDirectory() as tmp:
        regenerate(p.parse_args(), Path(tmp))
