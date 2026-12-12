#!/usr/bin/env python3
import argparse
import json
import os
import shlex
import shutil
import signal
import subprocess
import sys
import time
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parent
SOURCES = ROOT / "src"
PROBE_CONFIG = "perplayermemories-regression.mixins.json"
RESULT = "regression-result.json"
CLEAN_STOP = "Shutdown completed!"
BAD_STOP = ("Exception while shutting down:", "Forcing shutdown!", "Failed to shutdown ", "Failed to run task!")
MOD_CONFIG = Path("mods/xytronix_PerPlayerMemories/config.json")
REPLACED_WARNING = "handles the teleporter limit and PerPlayerTeleporterLimit and TeleporterLimits have no effect"


class Failure(Exception):
    pass


def arguments():
    parser = argparse.ArgumentParser(
        description="Boots a real Hytale server with Hyinit, Refixes and PerPlayerMemories and runs the regression")
    parser.add_argument("refixes_jar", type=Path, help="Refixes JAR that goes into earlyplugins beside the mod")
    parser.add_argument("--mod-jar", type=Path, required=True, help="PerPlayerMemories JAR")
    parser.add_argument("--hyinit-jar", type=Path, required=True)
    parser.add_argument("--server-jar", type=Path, required=True, help="Hytale server JAR")
    parser.add_argument("--assets", type=Path, required=True, help="Assets.zip or asset directory of the same Hytale version")
    parser.add_argument("--java-home", type=Path, default=os.environ.get("JAVA_HOME"), help="JDK 25 or newer")
    parser.add_argument("--output-dir", type=Path, required=True, help="new or empty directory for the runtime and logs")
    parser.add_argument("--server-heap", default="4g")
    parser.add_argument("--boot-timeout", type=int, default=900, help="seconds until the result file must exist")
    parser.add_argument("--stop-timeout", type=int, default=120, help="seconds for a clean stop")
    parser.add_argument("--placement-mod", type=Path,
                        help="mod JAR that replaces PlacementCountCondition, booted once more in mods to expect the"
                             " warning")
    args = parser.parse_args()
    if args.java_home is None:
        parser.error("set --java-home or JAVA_HOME")
    return args


def resolve(path):
    path = path.expanduser().resolve()
    if not path.exists():
        raise Failure(f"not found: {path}")
    return path


def run(command, cwd, log):
    command = list(map(str, command))
    print(f"[run] {shlex.join(command)}", flush=True)
    with log.open("wb") as stream:
        code = subprocess.run(command, cwd=cwd, stdout=stream, stderr=subprocess.STDOUT).returncode
    if code != 0:
        print(log.read_text(errors="replace")[-8000:], file=sys.stderr)
        raise Failure(f"{command[0]} exited {code}, inspect {log}")


def probe_jar(java_home, classpath, out):
    classes = out / "probe-classes"
    classes.mkdir()
    sources = sorted(SOURCES.rglob("*.java"))
    run([java_home / "bin/javac", "-J-Xmx512m", "--release", "25", "-proc:none", "-nowarn",
         "-cp", os.pathsep.join(map(str, classpath)), "-d", classes, *sources], out, out / "logs" / "compile-probe.log")
    jar_path = out / "PerPlayerMemoriesRegression.jar"
    with zipfile.ZipFile(jar_path, "w", compression=zipfile.ZIP_DEFLATED) as jar:
        for path in sorted(classes.rglob("*.class")):
            jar.write(path, path.relative_to(classes).as_posix())
        jar.writestr("manifest.json", json.dumps({
            "Group": "LocalVerification", "Name": "PerPlayerMemoriesRegression", "Version": "1.0.0",
            "Mixins": [PROBE_CONFIG]}))
        jar.writestr(PROBE_CONFIG, json.dumps({
            "required": True, "minVersion": "0.8", "package": "local.perplayermemories.regression.mixin",
            "mixins": ["MixinRegressionServer"], "injectors": {"defaultRequire": 1}}))
    return jar_path


def stop(process):
    for action in (signal.SIGTERM, signal.SIGKILL):
        try:
            os.killpg(process.pid, action)
        except ProcessLookupError:
            return
        try:
            process.wait(timeout=10)
            return
        except subprocess.TimeoutExpired:
            pass


def boot(args, java_home, hyinit, server, assets, runtime, log_path):
    command = [java_home / "bin/java", f"-Xmx{args.server_heap}", "-Xms128m", "-XX:ActiveProcessorCount=2",
               "-Djava.awt.headless=true", f"-Djava.io.tmpdir={runtime / 'tmp'}",
               "--add-opens", "java.base/sun.misc=ALL-UNNAMED", "--add-opens", "java.base/jdk.internal.misc=ALL-UNNAMED",
               "-jar", hyinit, "--server-jar", server, "--accept-early-plugins", "--disable-sentry",
               f"--assets={assets}", "--auth-mode=offline", "--bind=127.0.0.1:0", f"--prefab-cache={runtime / 'prefab-cache'}",
               "--disable-cpb-build", "--disable-file-watcher"]
    command = list(map(str, command))
    (runtime / "tmp").mkdir()
    print(f"[boot] {shlex.join(command)}", flush=True)
    result = runtime / RESULT
    started = time.monotonic()
    stopping = None
    with log_path.open("wb") as log:
        process = subprocess.Popen(command, cwd=runtime, stdin=subprocess.PIPE, stdout=log, stderr=subprocess.STDOUT,
                                   start_new_session=True)
        try:
            while process.poll() is None:
                now = time.monotonic()
                if stopping is None and result.is_file():
                    process.stdin.write(b"stop\n")
                    process.stdin.flush()
                    stopping = now
                if stopping is not None and now - stopping > args.stop_timeout:
                    raise Failure(f"no clean stop within {args.stop_timeout}s, inspect {log_path}")
                if stopping is None and now - started > args.boot_timeout:
                    raise Failure(f"no {RESULT} within {args.boot_timeout}s, inspect {log_path}")
                time.sleep(0.2)
        finally:
            stop(process)
    return process.returncode, stopping is not None


def main():
    args = arguments()
    java_home = resolve(args.java_home)
    refixes, mod, hyinit, server, assets = map(resolve, (args.refixes_jar, args.mod_jar, args.hyinit_jar,
                                                       args.server_jar, args.assets))
    placement_mod = resolve(args.placement_mod) if args.placement_mod else None
    out = args.output_dir.expanduser().resolve()
    if out.exists() and any(out.iterdir()):
        raise Failure(f"output directory is not empty: {out}")
    (out / "logs").mkdir(parents=True)
    probe = probe_jar(java_home, (server, hyinit, mod), out)
    cases = [("per-player", {}, None), ("shared", {"PerPlayerTeleporterLimit": False}, None)]
    if placement_mod:
        cases.append(("placement-mod", {}, placement_mod))
    results = {}
    for name, config, extra in cases:
        results[name] = boot_case(args, java_home, hyinit, server, assets, out, name, (refixes, mod, probe), config,
                                  extra)
    (out / RESULT).write_text(json.dumps(results, indent=2) + "\n")
    for name, result in results.items():
        print(f"PASS {name} {out / name / RESULT}", flush=True)


def boot_case(args, java_home, hyinit, server, assets, out, name, early, config, extra):
    runtime = out / name / "runtime"
    (runtime / "earlyplugins").mkdir(parents=True)
    for jar in early:
        shutil.copy2(jar, runtime / "earlyplugins" / jar.name)
    if config:
        (runtime / MOD_CONFIG).parent.mkdir(parents=True)
        (runtime / MOD_CONFIG).write_text(json.dumps(config, indent=2) + "\n")
    if extra:
        (runtime / "mods").mkdir()
        shutil.copy2(extra, runtime / "mods" / extra.name)
    log_path = out / "logs" / f"server-{name}.log"
    code, stopped = boot(args, java_home, hyinit, server, assets, runtime, log_path)
    text = log_path.read_text(errors="replace")
    try:
        result = json.loads((runtime / RESULT).read_text())
    except (OSError, ValueError):
        result = {"status": "missing"}
    result["exitCode"] = code
    result["cleanStop"] = stopped and CLEAN_STOP in text and not any(marker in text for marker in BAD_STOP)
    result["replacedWarning"] = REPLACED_WARNING in text
    result["refixesJar"] = str(early[0])
    result["modJar"] = str(early[1])
    result["placementMod"] = str(extra) if extra else None
    result["log"] = str(log_path)
    (out / name / RESULT).write_text(json.dumps(result, indent=2) + "\n")
    print(f"[{name}] {json.dumps(result, indent=2)}", flush=True)
    if result.get("status") != "passed":
        raise Failure(f"{name}: the regression did not pass: {result.get('error', result.get('status'))},"
                      f" inspect {log_path}")
    if code != 0 or not result["cleanStop"]:
        raise Failure(f"{name}: the server did not stop cleanly, exit {code}, inspect {log_path}")
    if result["perPlayerTeleporterLimit"] != ("PerPlayerTeleporterLimit" not in config):
        raise Failure(f"{name}: config.json did not set PerPlayerTeleporterLimit, inspect {log_path}")
    if result["replacedWarning"] != (extra is not None):
        raise Failure(f"{name}: the replaced teleporter limit warning must appear only with --placement-mod,"
                      f" inspect {log_path}")
    if extra and not result["perPlayerMemories.teleporterLimit"].startswith("replaced by "):
        raise Failure(f"{name}: Teleporter_Try_Place must be replaced by {extra.name}, inspect {log_path}")
    return result


if __name__ == "__main__":
    try:
        main()
    except Failure as failure:
        print(f"FAIL {failure}", file=sys.stderr, flush=True)
        sys.exit(1)
