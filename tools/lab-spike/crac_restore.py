#!/usr/bin/env python3
"""Time a CRaC restore of the dedicated server in a container.

Usage: crac_restore.py ZULU_HOME WORKTREE ENGINE IMAGE_DIR [N]

Starts `java -XX:CRaCRestoreFrom=IMAGE_DIR` in a fresh debian container (same mounts as
crac_linux.sh), writes `time query gametime` to its stdin straight away, and reports the
time from `docker run` to the reply. Repeats N times (default 3). Also times a bare
`docker run ... true` so container overhead can be subtracted.
Set DOCKER_EXTRA (e.g. --privileged, needed by criuengine) for extra docker run args.
"""
import os
import statistics
import subprocess
import sys
import time


def docker_base(zulu, worktree, name):
    home = os.path.expanduser("~")
    extra = os.environ.get("DOCKER_EXTRA", "").split()
    return ["docker", "run", "--rm", "-i", "--name", name, *extra,
            "-v", f"{zulu}:/opt/zulu:ro",
            "-v", f"{home}/.gradle/caches:{home}/.gradle/caches:ro",
            "-v", f"{worktree}:{worktree}:ro",
            "-v", "/private/tmp/labspike:/tmp/labspike",
            "-w", "/tmp/labspike/run3", "debian:bookworm-slim"]


def main():
    zulu, worktree, engine, image = sys.argv[1:5]
    n = int(sys.argv[5]) if len(sys.argv) > 5 else 3
    t0 = time.monotonic()
    subprocess.run(docker_base(zulu, worktree, "labcrac-noop") + ["true"], check=True)
    print(f"bare docker run overhead: {time.monotonic() - t0:.2f}s", flush=True)
    results = []
    for i in range(n):
        cmd = docker_base(zulu, worktree, "labcrac-restore") + [
            "/opt/zulu/bin/java", f"-XX:CRaCEngine={engine}", f"-XX:CRaCRestoreFrom={image}"]
        t0 = time.monotonic()
        p = subprocess.Popen(cmd, stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                             stderr=subprocess.STDOUT, text=True, bufsize=1)
        p.stdin.write("time query gametime\n")
        p.stdin.flush()
        got = None
        lines = []
        restored = None
        for line in p.stdout:
            lines.append(line)
            if "Restore successful" in line and restored is None:
                restored = time.monotonic() - t0
                print(f"[{i + 1}] engine reported restore at {restored:.2f}s", flush=True)
            if "The game time is" in line:
                got = time.monotonic() - t0
                print(f"[{i + 1}] restored+responsive in {got:.2f}s :: {line.strip()[:120]}", flush=True)
                break
            if time.monotonic() - t0 > 60:
                break
        if got is None:
            print(f"[{i + 1}] no reply; last lines:\n" + "".join(lines[-15:]), flush=True)
        else:
            results.append(got)
        try:
            p.stdin.write("stop\n")
            p.stdin.flush()
            p.wait(timeout=30)
        except Exception:  # noqa: BLE001
            subprocess.run(["docker", "rm", "-f", "labcrac-restore"], capture_output=True)
            p.kill()
        time.sleep(1)
    if results:
        print(f"median={statistics.median(results):.2f}s min={min(results):.2f}s max={max(results):.2f}s n={len(results)}")


if __name__ == "__main__":
    main()
