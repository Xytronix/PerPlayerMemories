#!/usr/bin/env python3
"""Verify shipped fingerprints against available approved servers without modifying the build."""

import argparse
import json
from pathlib import Path
import shutil
import subprocess
import tempfile
import zipfile


RESOURCE = "META-INF/hyinit/fingerprints.json"


def fingerprints(jar):
    with zipfile.ZipFile(jar) as archive:
        return json.loads(archive.read(RESOURCE))["servers"]


def check(args, work, version, approved):
    channel = "pre-release" if "-pre." in version else "release"
    name = f"Server-{version}.jar"
    server = args.servers / name
    retired = False
    if not server.is_file():
        url = f"https://maven.hytale.com/{channel}/com/hypixel/hytale/Server/{version}/{name}"
        server = work / name
        status = subprocess.check_output(["curl", "-sSL", "--max-time", "120", "-w", "%{http_code}",
                                          "-o", server, url], text=True)
        if status not in ("200", "404"):
            raise SystemExit(f"HTTP {status} fetching {url}")
        if status == "404":
            retired = True
            server = args.servers / f"{channel}.jar"
            print(f"Hytale {version} is no longer published. Checking member coverage on {server} instead.", flush=True)
    candidate = work / args.mod.name
    shutil.copyfile(args.mod, candidate)
    subprocess.run(["java", "-jar", args.hyinit, "--write-fingerprints", candidate,
                    "--server-jar", server], check=True)
    ((current, generated),) = fingerprints(candidate).items()
    if not retired:
        if current != version or generated != approved:
            raise SystemExit(f"Reviewed fingerprints differ for Hytale {version}. Review the changes before updating them.")
        print(f"Hytale {version}: verified reviewed fingerprints")
        return
    # Hashes may change on newer servers. Never adopt those hashes as an approved baseline.
    for key in ("mixins", "at"):
        if generated.get(key, {}) != approved.get(key, {}):
            raise SystemExit(f"{key} target coverage changed between Hytale {version} and {current}. Review the targets.")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("hyinit", type=Path)
    parser.add_argument("mod", type=Path)
    parser.add_argument("servers", type=Path, help="Server-<version>.jar files plus release.jar and pre-release.jar")
    args = parser.parse_args()
    with tempfile.TemporaryDirectory() as work:
        for version, approved in fingerprints(args.mod).items():
            check(args, Path(work), version, approved)


if __name__ == "__main__":
    main()
