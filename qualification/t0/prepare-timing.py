"""Prepare and check the two exact T0.4 prompts without running a timing measurement."""
import argparse
import json
from pathlib import Path
import runpy
import subprocess

HERE = Path(__file__).resolve().parent
BASE = runpy.run_path(str(HERE / "verify.py"))

if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for flag in ("ei", "gpu", "model", "engine-jar", "kernels-jar", "fixtures", "out"):
        parser.add_argument("--" + flag, required=True, type=Path)
    args = parser.parse_args()
    work = args.out.resolve()
    work.mkdir(mode=0o700, parents=True, exist_ok=False)
    BASE["check"](BASE["file_hash"](args.model), BASE["FROZEN"]["checkpoint_sha256"], "qualified model")
    cp = BASE["prepare_inputs"](args, work)
    subprocess.run(["javac", "--release", "25", "-cp", cp, "-d", work, HERE / "EncodingTiming.java"], check=True)
    main = BASE["PACKAGE"] + ".EncodingTiming"
    subprocess.run(["java", "-cp", cp, main, "prepare", args.model, work], check=True)
    # The commands include approved local paths. This directory stays on the fixture host.
    commands = [["java", "-cp", cp, main, str(depth), str(args.model.resolve()), str(work)] for depth in (4096, 32768)]
    record = {"protocol": "v2", "prepared_only": True, "commands": commands, "source_sha256": {
        name: BASE["file_hash"](work / name) for name in ("short-prefix.txt", "extra-prefix.txt")}}
    (work / "workloads.json").write_text(json.dumps(record, indent=2) + "\n")
