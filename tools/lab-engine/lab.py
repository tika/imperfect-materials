#!/usr/bin/env python3
"""Command-line client for the persistent Lab engine."""

import argparse
import json
import os
from pathlib import Path
import socket
import sys


ROOT = Path(__file__).resolve().parents[2]
DEFAULT_SOCKET = ROOT / "run/lab-engine/control/lab.sock"


class LabError(RuntimeError):
    pass


def call(command, arguments=None, *, endpoint=None, timeout=120):
    """Send one request and return the result object."""
    endpoint = endpoint or os.environ.get("LAB_SOCKET") or DEFAULT_SOCKET
    request = {**(arguments or {}), "command": command}
    try:
        with socket.socket(socket.AF_UNIX, socket.SOCK_STREAM) as connection:
            connection.settimeout(timeout)
            connection.connect(os.fspath(endpoint))
            connection.sendall((json.dumps(request, allow_nan=False) + "\n").encode("utf-8"))
            with connection.makefile("rb") as stream:
                line = stream.readline()
    except (FileNotFoundError, ConnectionRefusedError) as exc:
        raise LabError(f"No Lab engine listening at {endpoint}; start ./gradlew runLabEngine") from exc
    except TimeoutError as exc:
        raise LabError("Timed out waiting for the Lab engine; check status before retrying") from exc
    except OSError as exc:
        raise LabError(f"Lab socket error at {endpoint}: {exc}") from exc

    if not line:
        raise LabError("Lab engine closed the connection without replying")
    try:
        response = json.loads(line)
        if response["ok"]:
            return response["result"]
        raise LabError(response["error"])
    except (KeyError, TypeError, ValueError) as exc:
        raise LabError("Invalid JSON response from the Lab engine") from exc


def main():
    sys.dont_write_bytecode = True
    import pool
    import render_frame

    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--socket", help="Unix socket path (default: LAB_SOCKET or the project's engine socket)")
    parser.add_argument("--timeout", type=float, help="Socket or frame timeout in seconds (default: 120, or 220 for frame)")
    commands = parser.add_subparsers(dest="command", required=True)
    commands.add_parser("status", help="Show server tick state and the most recent scenario")
    run = commands.add_parser("run", help="Start a registered scenario from lab/scenarios")
    run.add_argument("scenario")
    run.add_argument("--wait", action="store_true", help="Wait for the scenario result (requires a thawed world)")
    commands.add_parser("freeze", help="Freeze simulation ticks")
    commands.add_parser("thaw", help="Resume ordinary simulation ticks")
    for name in ("step", "sprint"):
        tick = commands.add_parser(name, help=f"{name.capitalize()} a number of simulation ticks")
        tick.add_argument("ticks", type=int)
    for name in ("block", "block-entity"):
        inspect = commands.add_parser(name, help=f"Inspect {name} data at absolute coordinates")
        for axis in ("x", "y", "z"):
            inspect.add_argument(axis, type=int)
        inspect.add_argument("--dimension")
    entity = commands.add_parser("entity", help="Inspect a loaded entity by UUID or runtime id")
    entity.add_argument("entity")
    entity.add_argument("--dimension")
    timeline = commands.add_parser("timeline", help="Read a page of timeline events")
    timeline.add_argument("--offset", type=int)
    timeline.add_argument("--limit", type=int)
    commands.add_parser("reload", help="Reload server data packs, like /reload")
    hotswap = commands.add_parser("hotswap", help="Redefine already loaded mod classes from build output")
    hotswap.add_argument("classes", nargs="+", metavar="CLASS")
    frame_parser = commands.add_parser("frame", help="Capture a deterministic PNG frame at a frozen tick")
    render_frame.add_frame_arguments(frame_parser)
    pool.add_commands(commands)
    args = vars(parser.parse_args())
    command = args.pop("command").replace("-", "_")
    endpoint = args.pop("socket")
    timeout = args.pop("timeout")
    if timeout is None:
        timeout = 220 if command == "frame" else 120
    if command == "thaw":
        command = "freeze"
        args["enabled"] = False
    try:
        result = pool.route(command, args, timeout)
        if result is None and command == "frame":
            result = render_frame.frame(
                {key: value for key, value in args.items() if value is not None},
                engine_call=lambda cmd, req=None: call(cmd, req, endpoint=endpoint, timeout=min(timeout, 30)),
                timeout=timeout,
            )
        elif result is None:
            result = call(command, {key: value for key, value in args.items() if value is not None},
                          endpoint=endpoint, timeout=timeout)
    except (LabError, render_frame.FrameError, ValueError) as exc:
        parser.exit(1, f"lab: {exc}\n")
    print(json.dumps(result, indent=2, ensure_ascii=False))
    return int(command == "run" and result.get("state") == "failed")


if __name__ == "__main__":
    raise SystemExit(main())
