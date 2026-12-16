"""Untimed Java 25 comparison checks inside an authorized Burr host window."""

import argparse
import hashlib
import json
import os
from pathlib import Path
import subprocess


HERE = Path(__file__).resolve().parent
ROOT = HERE.parents[2]
SCALAR = ROOT / "qualification/scalar"
VECTOR = ["--add-modules", "jdk.incubator.vector"]


def digest(path):
    with path.open("rb") as source:
        return hashlib.file_digest(source, "sha256").hexdigest()


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--model", type=Path, required=True)
    parser.add_argument("--engine-jar", type=Path, required=True)
    parser.add_argument("--kernels-jar", type=Path, required=True)
    parser.add_argument("--stage", type=Path, default=ROOT / ".release-staging/dd58e78")
    parser.add_argument("--out", type=Path, required=True)
    args = parser.parse_args()
    marker = ROOT.parent / "split-work/phase3/timing-window-active"
    if not marker.is_file() or "Burr session" not in marker.read_text():
        raise SystemExit("Run inside Larry's authorized Burr window under the shared controller")
    fd = int(os.environ.get("DYNAMISGPU_BENCHMARK_LOCK_FD", "-1"))
    if fd < 0 or not os.path.samestat(os.fstat(fd), os.stat("/tmp/dynamis-gpu-benchmark.lock")):
        raise SystemExit("Expected the inherited shared benchmark lock descriptor")
    out = args.out.resolve()
    out.mkdir(mode=0o700, exist_ok=False)

    def run(name, *command):
        with (out / f"{name}.log").open("xb") as log:
            subprocess.run(command, stdout=log, stderr=subprocess.STDOUT, check=True)

    run("host", "sh", HERE.parent / "mac-info.sh")
    if "hw.memsize=137438953472" not in (out / "host.log").read_text().splitlines():
        raise ValueError("Expected 128 GiB of physical memory")
    run("java", "java", "-XshowSettings:properties", "-version")
    runtime = {line.strip() for line in (out / "java.log").read_text().splitlines()}
    if not {"java.specification.version = 25", "os.arch = aarch64"} <= runtime:
        raise ValueError("Expected a native Java 25 runtime")
    manifest = json.loads((ROOT / "qualification/t0/manifest.json").read_bytes())
    for jar in (args.engine_jar, args.kernels_jar):
        if digest(jar) != manifest["jars"].get(jar.name):
            raise ValueError(f"Unqualified exporter dependency: {jar.name}")
    pins = json.loads((SCALAR / "identity-vector.json").read_bytes())
    if digest(args.model) != pins["model_sha256"]:
        raise ValueError("Model differs from the qualified checkpoint")
    checksums = (ROOT / "qualification/releases/0.1.0/SHA256SUMS").read_text()
    jars = []
    for line in checksums.splitlines():
        expected, name = line.split()
        if name.endswith(".jar"):
            path = args.stage / name
            if digest(path) != expected:
                raise ValueError(f"Changed staged artifact: {name}")
            jars.append(path)

    exporter = out / "exporter"
    classes = out / "classes"
    exporter.mkdir()
    classes.mkdir()
    engine_cp = os.pathsep.join(map(str, (exporter, args.engine_jar, args.kernels_jar)))
    run("compile-exporter", "javac", "--release", "25", "-cp", engine_cp, "-d", exporter,
        SCALAR / "ExportDefinition.java")
    run("export", "java", "-cp", engine_cp, "org.dynamisengine.nn.inference.llama31metal.ExportDefinition",
        args.model, out / "definition.bin")

    cp = os.pathsep.join(map(str, [*jars, classes]))
    sources = [SCALAR / "ScalarParity.java", HERE / "E2Encoder.java", HERE / "VectorClasses.java",
               HERE / "E2ParityTest.java"]
    run("compile", "javac", "--release", "25", *VECTOR, "-cp", cp, "-d", classes, *sources)
    for mode in ("REFERENCE", "SCALAR", "VECTOR"):
        flags = VECTOR if mode == "VECTOR" else []
        run(mode, "java", *flags, "-cp", cp, "E2ParityTest", mode, out, pins["definition_id"])
        print((out / f"{mode}.log").read_text().strip())
    artifacts = [*jars, *sources, args.engine_jar, args.kernels_jar, out / "definition.bin",
                 *sorted(classes.rglob("*.class"))]
    with (out / "artifacts.json").open("x") as report:
        json.dump({str(path.resolve()): digest(path) for path in artifacts}, report, indent=2)


if __name__ == "__main__":
    main()
