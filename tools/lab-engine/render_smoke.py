"""Capture the same fixed-tick scene twice and compare real framebuffer pixels."""

import argparse
import json
from pathlib import Path
import subprocess
import sys
import tempfile
import time

sys.dont_write_bytecode = True
from lab import LabError, call
from pool import Launch, ROOT
from render_frame import frame


def smoke(reference=None):
    if reference is not None:
        ref_path = Path(reference).expanduser()
        if not ref_path.is_absolute() and not ref_path.exists() and (ROOT / ref_path).is_file():
            ref_path = ROOT / ref_path
        if not ref_path.is_file():
            raise FileNotFoundError(f"Reference PNG not found: {reference}")
        reference = str(ref_path.resolve())
    subprocess.run(["./gradlew", "prepareLabPoolEngine", "renderClasses", "downloadAssets"],
                   cwd=ROOT, check=True)
    log = ROOT / "build/lab/frames/engine.log"
    log.parent.mkdir(parents=True, exist_ok=True)
    run_dir = ROOT / "run"
    run_dir.mkdir(exist_ok=True)
    temp_root = run_dir if len(str(run_dir / "fs-12345678/world/control/lab.sock")) < 100 else Path("/tmp")
    with tempfile.TemporaryDirectory(prefix="fs-", dir=temp_root) as directory:
        directory = Path(directory)
        launch = directory / "launch"
        world = directory / "world"
        launch.mkdir()
        world.mkdir()
        engine = Launch.snapshot(launch, None)
        endpoint = world / "control/lab.sock"

        def engine_call(command, args=None):
            return call(command, args, endpoint=endpoint, timeout=30)

        with log.open("wb") as console, subprocess.Popen(engine.engine(world), cwd=world,
                                                         stdout=console, stderr=subprocess.STDOUT) as process:
            try:
                deadline = time.monotonic() + 90
                while True:
                    try:
                        engine_call("status")
                        break
                    except LabError:
                        if time.monotonic() >= deadline or process.poll() is not None:
                            raise RuntimeError(f"The test engine did not start; see {log}")
                        time.sleep(0.1)
                engine_call("freeze")
                scene = engine_call("run", {"scenario": "assay_and_chest"})
                tick = engine_call("sprint", {"ticks": 60})["game_time"]
                x, y, z = scene["origin"]
                camera = {"x": x + 1.5, "y": y + 3.5, "z": z - 3.5, "yaw": 0, "pitch": 20,
                          "dimension": scene["dimension"]}
                arguments = {"tick": tick, "camera": camera}
                first_arguments = {**arguments, "reference": reference} if reference is not None else arguments
                first = frame(first_arguments, engine_call=engine_call)
                second = frame({**arguments, "reference": first["path"]}, engine_call=engine_call)
                shifted = {"tick": tick, "camera": {**camera, "yaw": 45}, "reference": first["path"]}
                third = frame(shifted, engine_call=engine_call)
                print(json.dumps({"reference": first, "same_camera": second, "different_camera": third}, indent=2))
                if not second["comparison"]["equal"] or third["comparison"]["equal"]:
                    raise RuntimeError("Same-camera frames must match; a changed camera must change the frame")
                if reference is not None:
                    comparison = first.get("comparison") or {}
                    if not comparison.get("equal") or comparison.get("changed_pixels") != 0:
                        raise RuntimeError(f"Captured frame did not match reference {reference}: {comparison}")
            finally:
                if process.poll() is None:
                    process.terminate()
                    try:
                        process.wait(timeout=10)
                    except subprocess.TimeoutExpired:
                        process.kill()


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--accept-eula", action="store_true", help="Accept https://www.minecraft.net/eula")
    parser.add_argument("--reference", help="Path to a saved reference PNG to verify against")
    args = parser.parse_args()
    if not args.accept_eula:
        parser.error("--accept-eula is required")
    smoke(reference=args.reference)
