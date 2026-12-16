"""Qualify the staged Burr runtime and conformance jars from an empty consumer repository."""
import argparse
import hashlib
import json
from pathlib import Path
import runpy
import subprocess
from tempfile import TemporaryDirectory
import zipfile
import xml.etree.ElementTree as ET

HERE = Path(__file__).resolve().parent
T0 = runpy.run_path(str(HERE / "t0/verify.py"))


def qualify(args):
    stage = json.loads((args.stage / "stage.json").read_text())
    revision = stage["source_commit"]
    version = stage["coordinates"].removeprefix("org.dynamisengine:burr:")
    base = "burr-" + version
    jar, suite, bundle = base + ".jar", base + "-conformance.jar", base + "-maven.zip"
    sums = stage["sha256"]
    if set(sums) != {jar, suite, bundle}:
        raise ValueError("Incomplete release asset set")
    for name, expected in sums.items():
        T0["check"](T0["file_hash"](args.stage / name), expected, name)
    prefix = f"{base}/repository/org/dynamisengine/burr/{version}/"
    with TemporaryDirectory() as tmp:
        work = Path(tmp)
        # Match EI's empty-repository install convention. Verify the POM from the source revision.
        installed = work / "repository/org/dynamisengine/burr" / version
        installed.mkdir(parents=True)
        with zipfile.ZipFile(args.stage / bundle) as archive:
            pom = base + ".pom"
            for name in (jar, suite, pom):
                data = archive.read(prefix + name)
                if name == pom:
                    T0["check"](ET.fromstring(data).findtext("{*}version"), version, "Maven coordinates")
                    T0["check"](data, T0["blob"](HERE, revision, "pom.xml"), "release POM")
                else:
                    T0["check"](hashlib.sha256(data).hexdigest(), sums[name], "installed " + name)
                (installed / name).write_bytes(data)
        for name in (jar, suite):
            with zipfile.ZipFile(installed / name) as artifact:
                lines = artifact.read("META-INF/MANIFEST.MF").decode().splitlines()
            if "Burr-Source-Revision: " + revision not in lines or "Implementation-Version: " + version not in lines:
                raise ValueError("Incorrect packaged source or version: " + name)
        args.candidate = installed / jar
        args.suite = installed / suite
        args.version = version
        args.revision = revision
        T0["run"](args, work)


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    for flag in ("stage", "ei", "gpu", "model", "engine-jar", "kernels-jar", "oracle", "fixtures", "report"):
        parser.add_argument("--" + flag, type=Path, required=True)
    args = parser.parse_args()
    qualify(args)
