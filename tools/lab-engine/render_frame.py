"""Coordinate a real one-shot Minecraft render client against a frozen Lab engine."""

from contextlib import contextmanager, suppress
import hashlib
import json
import math
import os
from pathlib import Path
import secrets
import signal
import subprocess
import tempfile
import time


ROOT = Path(__file__).resolve().parents[2]
OUTPUT = ROOT / "build/lab/frames"
CAMERA_FIELDS = {"x": 30_000_000, "y": 20_000_000, "z": 30_000_000, "yaw": 180, "pitch": 90}
FRAME_REQUIRED = ("tick", "camera")
FRAME_PROPERTIES = {
    "tick": {"type": "integer", "minimum": 0},
    "camera": {
        "type": "object",
        "properties": {
            **{key: {"type": "number", "minimum": -limit, "maximum": limit}
               for key, limit in CAMERA_FIELDS.items()},
            "dimension": {"type": "string", "minLength": 1},
        },
        "required": list(CAMERA_FIELDS),
        "additionalProperties": False,
    },
    "reference": {"type": "string", "minLength": 1, "description": "Path to a PNG to compare pixel by pixel."},
}


class FrameError(RuntimeError):
    pass


def add_frame_arguments(parser):
    parser.add_argument("tick", type=int, help="Exact frozen game time from Lab status")
    parser.add_argument("camera", type=json.loads, metavar="CAMERA_JSON")
    parser.add_argument("--reference", help="Path to a reference PNG")


def _validated_job(arguments):
    tick = arguments.get("tick")
    if type(tick) is not int or not 0 <= tick <= 2**63 - 1:
        raise ValueError("tick must be a nonnegative 64-bit integer")
    camera = arguments.get("camera")
    if not isinstance(camera, dict) or not CAMERA_FIELDS.keys() <= camera.keys() \
            or camera.keys() - CAMERA_FIELDS.keys() - {"dimension"}:
        raise ValueError("camera requires x, y, z, yaw and pitch; dimension is optional")
    for axis, limit in CAMERA_FIELDS.items():
        value = camera[axis]
        if type(value) not in (int, float) or not -limit <= value <= limit or not math.isfinite(value):
            raise ValueError(f"camera.{axis} must be a number between {-limit} and {limit}")
    dimension = camera.get("dimension", "minecraft:overworld")
    if not isinstance(dimension, str) or not dimension:
        raise ValueError("camera.dimension must be a dimension identifier")
    if ":" not in dimension:
        dimension = f"minecraft:{dimension}"
    return {"tick": tick, "camera": {**camera, "dimension": dimension}}


@contextmanager
def _client(directory, address, player):
    args = ["./gradlew", "--no-daemon", "runRenderNode", f"-Plab.render.job={directory}",
            f"-Plab.render.address={address}", f"-Plab.render.player={player}"]
    with (directory / "client.log").open("wb") as log:
        process = subprocess.Popen(args, cwd=ROOT, stdout=log, stderr=subprocess.STDOUT,
                                   start_new_session=True)
        try:
            yield process
        finally:
            if process.poll() is None:
                with suppress(ProcessLookupError):
                    os.killpg(process.pid, signal.SIGTERM)
                try:
                    process.wait(timeout=5)
                except subprocess.TimeoutExpired:
                    with suppress(ProcessLookupError):
                        os.killpg(process.pid, signal.SIGKILL)
                    process.wait()


def _wait_for(path, process, deadline):
    directory = path.parent
    while not path.is_file():
        error = directory / "capture-error.txt"
        if error.is_file():
            raise FrameError(error.read_text().strip())
        if process.poll() is not None:
            raise FrameError(f"Render client exited before creating {path.name} (exit {process.returncode})")
        if time.monotonic() >= deadline:
            raise FrameError(f"Timed out waiting for the render client to create {path.name}")
        time.sleep(0.1)


def frame(arguments, *, engine_call, timeout=220):
    """Return an artifact path and decoded pixel comparison using the selected engine's dispatcher."""
    job = _validated_job(arguments)
    reference = arguments.get("reference")
    if reference is not None and (not isinstance(reference, str) or not reference):
        raise ValueError("reference must be a PNG path")
    OUTPUT.mkdir(parents=True, exist_ok=True)
    directory = Path(tempfile.mkdtemp(prefix="frame-", dir=OUTPUT))
    try:
        if reference is not None:
            ref_path = Path(reference).expanduser()
            if not ref_path.is_absolute() and not ref_path.exists() and (ROOT / ref_path).is_file():
                ref_path = ROOT / ref_path
            image = ref_path.resolve().read_bytes()
            if not image.startswith(b"\x89PNG\r\n\x1a\n"):
                raise ValueError("reference must be a PNG image")
            (directory / "reference.png").write_bytes(image)
            job["reference"] = "reference.png"
        (directory / "job.json").write_text(json.dumps(job, allow_nan=False), encoding="utf-8")
    except OSError as error:
        raise FrameError(f"Could not prepare the frame request: {error}") from error

    player = "LabFrame" + secrets.token_hex(4)
    reservation = engine_call("frame_begin", {"tick": job["tick"], "camera": job["camera"], "player": player})
    handle = {"reservation": reservation["reservation"]}
    deadline = time.monotonic() + min(timeout, 220)
    try:
        with _client(directory, reservation["game_address"], player) as process:
            _wait_for(directory / "joined", process, deadline)
            while not engine_call("frame_pose", handle)["positioned"]:
                if time.monotonic() >= deadline or process.poll() is not None:
                    raise FrameError("The render player did not finish joining the engine")
                time.sleep(0.1)
            (directory / "posed").touch()
            _wait_for(directory / "capture.json", process, deadline)
            if process.wait(timeout=max(deadline - time.monotonic(), 1)):
                raise FrameError(f"Render client exited with status {process.returncode}")
            result = json.loads((directory / "capture.json").read_text())
    except BaseException as error:
        with suppress(Exception):
            engine_call("frame_end", handle)
        if isinstance(error, (FrameError, OSError, subprocess.SubprocessError)):
            raise FrameError(f"{error}; see {directory / 'client.log'}") from error
        raise
    engine_call("frame_end", handle)
    png = directory / "frame.png"
    return {**result, "engine_address": reservation["game_address"], "tick": job["tick"], "camera": job["camera"],
            "path": str(png), "sha256": hashlib.sha256(png.read_bytes()).hexdigest()}
