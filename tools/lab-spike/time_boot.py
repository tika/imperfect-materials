#!/usr/bin/env python3
"""Launch a command that boots a Minecraft server, time until the 'Done (' line, then stop it.

Usage: time_boot.py LOGFILE [--keep SECONDS] -- cmd args...

Writes every output line with a relative timestamp to LOGFILE. On 'Done (' it prints
the elapsed time, optionally keeps the server alive for --keep seconds (printing the PID
of the java child), then sends 'stop' on stdin and kills the process group if needed.
"""
import os
import signal
import subprocess
import sys
import threading
import time

STOP_WAIT = float(os.environ.get("STOP_WAIT", "60"))


def main():
    argv = sys.argv[1:]
    log = argv.pop(0)
    keep = 0.0
    if argv and argv[0] == "--keep":
        keep = float(argv[1])
        argv = argv[2:]
    if argv and argv[0] == "--":
        argv = argv[1:]
    t0 = time.monotonic()
    proc = subprocess.Popen(argv, stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                            stderr=subprocess.STDOUT, text=True, bufsize=1,
                            start_new_session=True)
    done = threading.Event()
    result = {}

    def reader():
        with open(log, "w") as f:
            for line in proc.stdout:
                t = time.monotonic() - t0
                f.write(f"{t:9.3f} {line}")
                f.flush()
                if "Done (" in line and "done_at" not in result:
                    result["done_at"] = t
                    result["line"] = line.strip()
                    done.set()
        done.set()

    th = threading.Thread(target=reader, daemon=True)
    th.start()
    done.wait(timeout=1800)
    if "done_at" in result:
        print(f"DONE {result['done_at']:.3f}s :: {result['line']}", flush=True)
    else:
        print("NO_DONE_LINE (process exited or timeout)", flush=True)
    if keep:
        time.sleep(keep)
    try:
        proc.stdin.write("stop\n")
        proc.stdin.flush()
    except Exception as e:  # noqa: BLE001
        print(f"stdin write failed: {e}")
    try:
        proc.wait(timeout=STOP_WAIT)
        print(f"exited rc={proc.returncode} after stop at {time.monotonic() - t0:.1f}s")
    except subprocess.TimeoutExpired:
        print("stop via stdin did not exit; SIGINT/SIGTERM to process group")
        os.killpg(proc.pid, signal.SIGINT)
        try:
            proc.wait(timeout=15)
        except subprocess.TimeoutExpired:
            os.killpg(proc.pid, signal.SIGTERM)
        try:
            proc.wait(timeout=30)
        except subprocess.TimeoutExpired:
            os.killpg(proc.pid, signal.SIGKILL)
    th.join(timeout=5)


if __name__ == "__main__":
    main()
