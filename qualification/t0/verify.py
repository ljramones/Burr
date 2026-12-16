"""Verify EI release bytes and frozen captures, then run fresh CPU oracle and prompt comparisons."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import shutil
import runpy
import subprocess
import sys
from tempfile import TemporaryDirectory

HERE = Path(__file__).resolve().parent
MANIFEST = json.loads((HERE / "manifest.json").read_text())
FROZEN = json.loads((HERE / "oracle-receipt.json").read_text())
PACKAGE = "org.dynamisengine.nn.inference.llama31metal"


def check(actual, expected, label):
    if actual != expected:
        raise ValueError(f"{label}: expected {expected}, got {actual}")


def file_hash(path):
    with path.open("rb") as source:
        return hashlib.file_digest(source, "sha256").hexdigest()


def blob(repo, revision, name):
    return subprocess.check_output(["git", "-C", repo, "show", f"{revision}:{name}"])


def prepare_inputs(args, work):
    commit = MANIFEST["ei_commit"]
    for name, expected in MANIFEST["ei_files"].items():
        content = blob(args.ei, commit, name)
        check(hashlib.sha256(content).hexdigest(), expected, name)
        dest = work / name
        dest.parent.mkdir(parents=True, exist_ok=True)
        dest.write_bytes(content)
    for name, expected in MANIFEST["capture_files"].items():
        check(file_hash(args.fixtures / name), expected, name)
    for jar in (args.engine_jar, args.kernels_jar):
        check(file_hash(jar), MANIFEST["jars"][jar.name], jar.name)

    rev = MANIFEST["prompt_source_commit"]
    docs = [blob(args.gpu, rev, name) for name in MANIFEST["extra_documents"]]
    short = (blob(args.gpu, rev, "README.md").decode() + "\n\n" + docs[0].decode())[:40000].encode()
    extra = b"\n\n".join(docs)
    for name, content in (("short", short), ("extra", extra)):
        check(hashlib.sha256(content).hexdigest(), MANIFEST[f"{name}_source_sha256"], name)
        (work / f"{name}.txt").write_bytes(content)
    for name in ("tokens-4k.csv", "tokens-32k.csv"):
        shutil.copyfile(work / "bench/fixtures" / name, work / name)

    cp = os.pathsep.join(map(str, (work, args.engine_jar.resolve(), args.kernels_jar.resolve())))
    return cp


def run(args, work):
    cp = prepare_inputs(args, work)
    parity = work / "src/test/java" / PACKAGE.replace(".", "/") / "TokenizerParity.java"
    subprocess.run(["javac", "--release", "25", "-cp", cp, "-d", work, parity, HERE / "PromptParity.java"], check=True)
    subprocess.run([sys.executable, "-B", work / "src/test/tokenizer/verify.py", args.model, cp,
                    "--oracle", args.oracle, "--receipt", work / "receipt.json"], check=True)
    check(json.loads((work / "receipt.json").read_text()), FROZEN, "fresh oracle receipt")
    subprocess.run(["java", "-cp", cp, PACKAGE + ".PromptParity", args.model, work], check=True)
    if args.candidate:
        qualify = runpy.run_path(str(HERE.parent / "scalar/verify.py"))["qualify"]
        report = qualify(work, args.model, args.oracle, args.candidate, cp,
                         getattr(args, "suite", None), getattr(args, "version", None), getattr(args, "revision", None))
        if args.report:
            args.report.write_text(json.dumps(report, indent=2) + "\n")
    print(f"Verified {len(MANIFEST['capture_files'])} existing capture files across four depth/mode combinations.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for flag in ("ei", "gpu", "model", "engine-jar", "kernels-jar", "oracle", "fixtures"):
        parser.add_argument("--" + flag, required=True, type=Path)
    parser.add_argument("--candidate", type=Path, help="also qualify a standalone Burr jar")
    parser.add_argument("--report", type=Path, help="output the candidate report after all checks pass")
    with TemporaryDirectory() as scratch:
        run(parser.parse_args(), Path(scratch))
