#!/usr/bin/env python3
"""Drive the local Imperfect Materials asset client via MCDev Probe."""
import argparse
import json
import os
from pathlib import Path
import shutil
import time
from urllib.error import HTTPError, URLError
from urllib.request import Request, urlopen


def request(port, route, body=None):
    headers = {"X-Mcdev-Token": os.getenv("IMPMAT_PROBE_TOKEN", "impmat-local")}
    payload = None
    if body is not None:
        headers["Content-Type"] = "application/json"
        payload = json.dumps(body).encode()
    req = Request(f"http://127.0.0.1:{port}{route}", data=payload, headers=headers)
    try:
        with urlopen(req, timeout=35) as response:
            result = json.load(response)
    except HTTPError as error:
        raise RuntimeError(error.read().decode()) from error
    if not result["ok"]:
        raise RuntimeError(str(result["error"]))
    return result["data"]


def stage(port):
    status = request(port, "/status")
    if status["inWorld"]:
        raise RuntimeError("Leave the current world before staging the asset scene.")
    world = request(port, "/world/singleplayer?name=ImperfectMaterialsAssets&mode=flat"
                  "&gamemode=creative&seed=146&reuse=true&backup=skip")
    for _ in range(90):
        status = request(port, "/status")
        if status["inWorld"] and status.get("screen") is None:
            break
        time.sleep(1)
    else:
        raise RuntimeError(f"The test world did not finish loading: {status}")

    commands = []
    if not world["openedExisting"]:
        commands.extend((
            "gamerule minecraft:send_command_feedback false",
            "gamerule minecraft:advance_time false",
            "gamerule minecraft:advance_weather false",
        ))
    commands.extend((
        "tp @s 0.5 81 -2.8 0 17",
        "execute unless block -5 80 -6 minecraft:smooth_stone run fill -5 80 -6 5 80 5 minecraft:smooth_stone",
        "execute unless block 0 81 0 impmat:example_block run setblock 0 81 0 impmat:example_block",
        "execute unless block -2 81 0 minecraft:cut_copper run setblock -2 81 0 minecraft:cut_copper",
        "execute unless block 2 81 0 minecraft:oxidized_cut_copper run setblock 2 81 0 minecraft:oxidized_cut_copper",
        "time set noon",
        "weather clear",
    ))
    for slot, (grade, index) in enumerate(zip("sabcd", (4, 3, 2, 1, 0))):
        commands.append(
            f'item replace entity @s hotbar.{slot} with '
            f'impmat:copper_ingot[impmat:grade="{grade}",minecraft:custom_model_data={{floats:[{index}.0f]}}]'
        )
    commands.extend(("item replace entity @s hotbar.8 with minecraft:air", "tp @s 0.5 81 -2.8 0 17"))
    for command in commands:
        request(port, "/command", {"cmd": command})
    request(port, "/action/inventory", {"op": "set-selected", "slot": 8})
    for _ in range(20):
        status = request(port, "/status")
        if tuple(status.get(f"playerPos{axis}") for axis in "XYZ") == (0.5, 81.0, -2.8):
            return status
        time.sleep(0.1)
    raise RuntimeError(f"The player did not reach the showcase camera: {status}")


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--port", type=int, default=39837)
    actions = parser.add_subparsers(dest="action", required=True)
    actions.add_parser("stage")
    actions.add_parser("status")
    command = actions.add_parser("command")
    command.add_argument("command")
    action = actions.add_parser("action")
    action.add_argument("name")
    action.add_argument("body", type=json.loads)
    shot = actions.add_parser("shot")
    shot.add_argument("path", type=Path)
    args = parser.parse_args()

    try:
        match args.action:
            case "stage":
                result = stage(args.port)
            case "status":
                result = request(args.port, "/status")
            case "command":
                result = request(args.port, "/command", {"cmd": args.command})
            case "action":
                result = request(args.port, f"/action/{args.name}", args.body)
            case "shot":
                result = request(args.port, "/screenshot")
                if not result["size"]:
                    raise RuntimeError("Minecraft did not save a screenshot.")
                source = Path(result["path"])
                if args.path.resolve() != source.resolve():
                    shutil.copyfile(source, args.path)
                result["copiedTo"] = str(args.path)
        print(json.dumps(result, indent=2))
    except (RuntimeError, URLError, OSError) as error:
        parser.exit(1, f"{error}\n")


if __name__ == "__main__":
    main()
