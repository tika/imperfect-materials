"""Supervisor and client for disposable Lab engines."""

import asyncio
from dataclasses import dataclass, field
import fcntl
import json
import os
from pathlib import Path
import re
import shlex
import shutil
import signal
import socket
import stat
import subprocess
import sys
import time
import uuid

sys.dont_write_bytecode = True

ROOT = Path(__file__).resolve().parents[2]
POOL = ROOT / "run/lp"  # Keep Unix socket paths short.
ENDPOINT = POOL / "pool.sock"
MODDEV = ROOT / "build/moddev"
MAIN_RESOURCES = ROOT / "build/resources/main"
BOOT_TIMEOUT = 90
MAX_READY = 8
DEFAULT_SET = "default"


class PoolError(ValueError):
    pass


def add_commands(commands):
    lease = commands.add_parser("lease", help="Lease a fresh engine from a warmed registration set")
    lease.add_argument("--registration-set", default=DEFAULT_SET)
    lease.add_argument("--wait", action="store_true", help="Wait for refill if no engine is ready")
    lease.add_argument("--frozen", action="store_true", help="Keep the leased engine frozen at its initial tick")
    release = commands.add_parser("release", help="Stop a leased engine")
    release.add_argument("lease_id")
    pool = commands.add_parser("pool", help="Manage background Lab engines")
    actions = pool.add_subparsers(dest="action", required=True)
    warm = actions.add_parser("warm", help="Build and warm a registration set in the background")
    warm.add_argument("--registration-set", default=DEFAULT_SET)
    warm.add_argument("--size", type=int, default=1, help="Number of standby engines to maintain")
    warm.add_argument("--accept-eula", action="store_true", help="Accept the Minecraft EULA for the pool")
    warm.add_argument("--jbr-home", help="JetBrains Runtime 25 home for enhanced class redefinition")
    actions.add_parser("status", help="List registration sets, engines and startup errors")
    actions.add_parser("stop", help="Stop the supervisor and all its engines")
    drain = actions.add_parser("drain", help="Stop refilling a registration set and retire its standby engines")
    drain.add_argument("--registration-set", default=DEFAULT_SET)


def tool_entries(tool, string, boolean):
    group = {"registration_set": string}
    return [
        tool("lease", "Lease a ready engine from a warmed registration set.",
             {**group, "wait_seconds": {"type": "number", "minimum": 0, "maximum": 110}, "frozen": boolean}),
        tool("release", "Stop a leased engine.", {"lease_id": string}, ("lease_id",)),
        tool("pool_warm", "Build and warm a registration set in the background.",
             {**group, "size": {"type": "integer", "minimum": 1, "maximum": MAX_READY},
              "accept_eula": boolean, "jbr_home": string}),
        tool("pool_status", "List registration sets, engines and startup errors."),
        tool("pool_drain", "Stop refilling a set and retire its standby engines.", group),
        tool("pool_stop", "Stop the supervisor and all its engines."),
    ]


def route(command, args, timeout):
    if command == "pool":
        command = "pool_" + args.pop("action")
    if command not in {"lease", "release", "pool_warm", "pool_status", "pool_stop", "pool_drain"}:
        return None
    if args.pop("wait", False):
        args["wait_seconds"] = max(0, min(110, timeout - 0.5))
    args = {key: value for key, value in args.items() if value is not None}
    if command == "pool_warm":
        _, _, home = warm_options(args)
        if home is not None:
            args["jbr_home"] = str(home)
        start_supervisor()
    return request(command, args, timeout)


def request(command, args, timeout):
    packet = json.dumps({**args, "command": command}, allow_nan=False).encode() + b"\n"
    try:
        with socket.socket(socket.AF_UNIX, socket.SOCK_STREAM) as connection:
            connection.settimeout(timeout)
            connection.connect(os.fspath(ENDPOINT))
            connection.sendall(packet)
            with connection.makefile("rb") as stream:
                reply = json.loads(stream.readline())
    except (FileNotFoundError, ConnectionRefusedError) as exc:
        if command == "pool_status":
            return {"running": False, "registration_sets": {}}
        if command == "pool_stop":
            return {"stopping": False}
        raise PoolError("No Lab pool running; start with lab pool warm") from exc
    except (OSError, ValueError) as exc:
        raise PoolError(f"Lab pool at {ENDPOINT}: {exc}") from exc
    if not reply["ok"]:
        raise PoolError(reply["error"])
    return reply["result"]


def start_supervisor():
    POOL.mkdir(mode=0o700, parents=True, exist_ok=True)
    if POOL.is_symlink() or stat.S_IMODE(POOL.stat().st_mode) != 0o700:
        raise PoolError(f"Lab pool directory must be a private (0700) directory: {POOL}")
    if request("pool_status", {}, 2)["running"]:
        return
    with (POOL / "supervisor.log").open("ab") as log:
        process = subprocess.Popen([sys.executable, __file__], cwd=ROOT, start_new_session=True,
                                   stdin=subprocess.DEVNULL, stdout=log, stderr=log)
    deadline = time.monotonic() + 3
    while time.monotonic() < deadline:
        if request("pool_status", {}, 1)["running"]:
            return
        process.poll()
        time.sleep(0.03)
    raise PoolError(f"Lab pool did not start; see {POOL / 'supervisor.log'}")


def set_name(args):
    name = args.get("registration_set", DEFAULT_SET)
    if not isinstance(name, str) or not re.fullmatch(r"[A-Za-z0-9][A-Za-z0-9_-]{0,47}", name):
        raise PoolError("registration_set must be 1–48 letters, digits, underscores or hyphens, starting with a letter or digit")
    return name


def warm_options(args):
    name = set_name(args)
    size = args.get("size", 1)
    if type(size) is not int or not 1 <= size <= MAX_READY:
        raise PoolError(f"size must be an integer between 1 and {MAX_READY}")
    accepted = args.get("accept_eula", False)
    if type(accepted) is not bool:
        raise PoolError("accept_eula must be true or false")
    if not accepted:
        eula = ROOT / "run/lab-engine/eula.txt"
        accepted = eula.is_file() and "eula=true" in eula.read_text().splitlines()
    if not accepted:
        raise PoolError("Accept the Minecraft EULA with lab pool warm --accept-eula")
    home = args.get("jbr_home") or os.environ.get("LAB_JBR_HOME") or None
    if home is not None:
        if not isinstance(home, str) or not home:
            raise PoolError("jbr_home must be a JBR 25 installation directory")
        home = Path(home).expanduser().resolve()
        if not os.access(home / "bin/java", os.X_OK):
            raise PoolError(f"No executable bin/java under {home}")
    return name, size, home


@dataclass
class Launch:
    directory: Path
    command: list
    resources: Path

    @classmethod
    def snapshot(cls, directory, home):
        # ModDevGradle emits a shell wrapper around an exec and Java argfiles. Read
        # the words without running the wrapper, so each engine can supply its cwd.
        script = (MODDEV / "runLabPoolEngine.sh").read_text().strip()
        words = shlex.split(script.removeprefix("(").removesuffix(")"))
        if len(words) < 6 or words[:1] != ["cd"] or words[2] != "exec":
            raise PoolError("Unexpected ModDevGradle Lab pool launch script")
        command = words[3:]
        if home is not None:
            command[:1] = [str(home / "bin/java"), "-XX:+AllowEnhancedClassRedefinition"]
        command.insert(1, f"-Dlab.engine.poolPid={os.getpid()}")
        mod_folders = next((arg for arg in command if arg.startswith("-Dfml.modFolders=")), None)
        if mod_folders is None:
            raise PoolError("ModDevGradle launch script has no mod folders")
        copies = {}
        for folder in mod_folders.split("=", 1)[1].split(os.pathsep):
            path = Path(folder.split("%%", 1)[1])
            target = directory / f"mod{len(copies)}"
            shutil.copytree(path, target)
            copies[str(path)] = str(target)
        resources = Path(copies.pop(str(MAIN_RESOURCES)))
        (directory / "server.properties").write_bytes((MODDEV / "labPoolServer.properties").read_bytes())
        # Keep the shared agent and launch argfiles stable across later Gradle builds.
        for name, origin in [("lab-agent.jar", ROOT / "build/lab/lab-agent.jar"),
                             ("labPoolEngineLog4j2.xml", MODDEV / "labPoolEngineLog4j2.xml")]:
            target = directory / name
            shutil.copyfile(origin, target)
            copies[str(origin)] = str(target)
        # This token is replaced per engine, so /reload can update that engine's
        # data without changing what the next refill will boot.
        copies[str(MAIN_RESOURCES)] = "LAB_POOL_MAIN_RESOURCES"
        command = [substitute(arg, copies) if arg == mod_folders else arg for arg in command]
        for index, arg in enumerate(command):
            if not arg.startswith("@"):
                continue
            origin = Path(arg[1:])
            template = directory / origin.name
            lines = origin.read_text().splitlines(keepends=True)
            template.write_text("".join(line if line.startswith("-Dlab.engine.classes=")
                                        else substitute(line, copies) for line in lines))
            command[index] = f"@{template}"
        return cls(directory, command, resources)

    def engine(self, directory):
        resources = directory / "resources"
        shutil.copytree(self.resources, resources)
        shutil.copyfile(self.directory / "server.properties", directory / "server.properties")
        (directory / "eula.txt").write_text("eula=true\n")
        replacement = {"LAB_POOL_MAIN_RESOURCES": str(resources), "LAB_POOL_OUTPUTS": str(directory / "outputs")}
        command = []
        for arg in self.command:
            if arg.startswith("@"):
                template = Path(arg[1:])
                path = directory / template.name
                path.write_text(substitute(template.read_text(), replacement))
                command.append(f"@{path}")
            else:
                command.append(substitute(arg, replacement))
        command[1:1] = [f"-Dlab.engine.poolDataSource={MAIN_RESOURCES / 'data'}",
                        f"-Dlab.engine.poolDataTarget={resources / 'data'}"]
        return command


def substitute(text, paths):
    for old, new in paths.items():
        text = text.replace(old, new)
    return text


@dataclass
class Group:
    name: str
    target: int
    home: Path | None
    directory: Path
    launch: Launch | None = None
    building: asyncio.Task | None = None
    retry: asyncio.TimerHandle | None = None
    backoff: int = 1
    error: str | None = None


@dataclass
class Engine:
    id: str
    group: Group
    directory: Path
    state: str = "starting"
    process: asyncio.subprocess.Process | None = None
    stopping: asyncio.Task | None = None
    game_address: str | None = None
    was_leased: bool = False

    @property
    def endpoint(self):
        return self.directory / "control/lab.sock"

    def metadata(self):
        return {"lease_id": self.id, "registration_set": self.group.name, "socket": str(self.endpoint),
                "game_address": self.game_address, "run_dir": str(self.directory),
                "pid": self.process.pid, "state": self.state}


class Supervisor:
    def __init__(self):
        self.groups = {}
        self.engines = {}
        self.tasks = set()
        self.build_lock = asyncio.Lock()
        self.changed = asyncio.Event()
        self.stop = asyncio.Event()

    def notify(self):
        self.changed.set()
        self.changed = asyncio.Event()

    def track(self, coroutine):
        task = asyncio.create_task(coroutine)
        self.tasks.add(task)
        task.add_done_callback(self.tasks.discard)
        return task

    def status(self):
        return {"running": True, "stopping": self.stop.is_set(), "pid": os.getpid(),
                "registration_sets": {name: self.group_status(group) for name, group in self.groups.items()}}

    def group_status(self, group):
        engines = [engine for engine in self.engines.values() if engine.group is group]
        return {"target": group.target, "building": group.building is not None,
                "starting": sum(engine.state == "starting" for engine in engines), "error": group.error,
                "ready": [engine.metadata() for engine in engines if engine.state == "ready"],
                "leased": [engine.metadata() for engine in engines if engine.state == "leased"],
                "jbr_home": str(group.home) if group.home else None}

    def warm(self, args):
        name, size, home = warm_options(args)
        group = self.groups.get(name)
        if group is None:
            directory = POOL / f"s-{uuid.uuid4().hex[:10]}"
            directory.mkdir()
            group = self.groups[name] = Group(name, size, home, directory)
        elif home is not None and home != group.home:
            raise PoolError("This set already has a JVM selection; use a new registration set")
        group.target = size
        if group.retry:
            group.retry.cancel()
            group.retry = None
        if group.launch is None and group.building is None:
            group.error = None
            group.building = self.track(self.build(group))
        self.refill(group)
        self.notify()
        return self.group_status(group)

    async def build(self, group):
        try:
            async with self.build_lock:
                if self.stop.is_set() or not group.target:
                    return
                log_path = group.directory / "build.log"
                with log_path.open("wb") as log:
                    process = await asyncio.create_subprocess_exec(
                        str(ROOT / "gradlew"), "-q", "prepareLabPoolEngine", cwd=ROOT,
                        stdin=subprocess.DEVNULL, stdout=log, stderr=log)
                    ready = asyncio.create_task(process.wait())
                    stopping = asyncio.create_task(self.stop.wait())
                    try:
                        await asyncio.wait({ready, stopping}, return_when=asyncio.FIRST_COMPLETED)
                        if self.stop.is_set():
                            await stop_process(process)
                            return
                        if process.returncode:
                            raise PoolError(f"Gradle exited {process.returncode}; see {log_path}")
                    finally:
                        stopping.cancel()
                # Retry a failed build against a clean snapshot directory.
                snapshot = group.directory / "launch"
                if snapshot.exists():
                    shutil.rmtree(snapshot)
                snapshot.mkdir()
                group.launch = await asyncio.to_thread(Launch.snapshot, snapshot, group.home)
        except (OSError, ValueError, KeyError, IndexError) as exc:
            group.error = str(exc)
        finally:
            group.building = None
            self.refill(group)
            self.notify()

    def refill(self, group):
        if self.stop.is_set() or group.launch is None or group.retry or not group.target:
            return
        standby = [engine for engine in self.engines.values()
                   if engine.group is group and engine.state in {"starting", "ready", "checking"}]
        for engine in standby[group.target:]:
            self.retire(engine)
        for _ in range(group.target - len(standby)):
            identifier = uuid.uuid4().hex[:16]
            engine = Engine(identifier, group, POOL / identifier)
            self.engines[identifier] = engine
            self.track(self.run_engine(engine))

    async def run_engine(self, engine):
        from lab import LabError, call

        group = engine.group
        log_path = engine.directory / "engine.log"
        try:
            engine.directory.mkdir()
            command = await asyncio.to_thread(group.launch.engine, engine.directory)
            if engine.state == "retiring" or self.stop.is_set():
                return
            # A fresh directory has no inherited world, mods, config, or TCP port.
            with log_path.open("wb") as log:
                engine.process = await asyncio.create_subprocess_exec(
                    *command, cwd=engine.directory, stdin=subprocess.DEVNULL, stdout=log, stderr=log)
            if engine.state == "retiring" or self.stop.is_set():
                return
            deadline = time.monotonic() + BOOT_TIMEOUT
            while engine.process.returncode is None and time.monotonic() < deadline:
                if engine.state == "retiring":
                    return
                if engine.endpoint.exists():
                    try:
                        status = await asyncio.to_thread(call, "status", endpoint=engine.endpoint, timeout=0.25)
                        address = status.get("game_address")
                        if not address:
                            raise PoolError("Engine status didn't report its game_address")
                        if engine.state == "retiring" or self.stop.is_set():
                            return
                        engine.game_address = address
                        engine.state = "ready"
                        group.error = None
                        group.backoff = 1
                        self.notify()
                        await engine.process.wait()
                        break
                    except LabError:
                        pass
                await asyncio.sleep(0.1)
            if engine.state != "retiring":
                if engine.process.returncode is None:
                    raise PoolError(f"Engine was not ready after {BOOT_TIMEOUT}s")
                raise PoolError(f"Engine {engine.id} exited with status {engine.process.returncode}")
        except (OSError, ValueError) as exc:
            if not self.stop.is_set() and engine.state != "retiring":
                log = log_path if engine.was_leased else group.directory / "last-boot.log"
                group.error = f"{exc}; see {log}"
                if not group.retry and group.target:
                    group.retry = asyncio.get_running_loop().call_later(group.backoff, self.retry, group)
                    group.backoff = min(15, group.backoff * 2)
        finally:
            if engine.stopping is not None:
                await engine.stopping
            elif engine.process is not None:
                await stop_process(engine.process)
            self.engines.pop(engine.id, None)
            if not engine.was_leased and engine.directory.exists():
                if engine.state != "retiring" and log_path.exists():
                    log_path.replace(group.directory / "last-boot.log")
                await asyncio.to_thread(shutil.rmtree, engine.directory)
            self.refill(group)
            self.notify()

    def retry(self, group):
        group.retry = None
        self.refill(group)

    def retire(self, engine):
        if engine.state == "retiring":
            return
        engine.state = "retiring"
        if engine.process is not None and engine.process.returncode is None:
            engine.stopping = self.track(stop_process(engine.process))

    async def lease(self, args):
        from lab import LabError, call

        group = self.groups.get(set_name(args))
        if group is None or not group.target:
            raise PoolError("Registration set is not warming; run lab pool warm --registration-set SET")
        wait = args.get("wait_seconds", 0)
        if type(wait) not in (int, float) or not 0 <= wait <= 110:
            raise PoolError("wait_seconds must be between 0 and 110")
        frozen = args.get("frozen", False)
        if type(frozen) is not bool:
            raise PoolError("frozen must be true or false")
        deadline = time.monotonic() + wait
        while not self.stop.is_set() and group.target:
            changed = self.changed
            for engine in list(self.engines.values()):
                if engine.group is not group or engine.state != "ready" or engine.process.returncode is not None:
                    continue
                engine.state = "checking"
                try:
                    if frozen:
                        await asyncio.to_thread(call, "status", endpoint=engine.endpoint, timeout=0.25)
                    else:
                        await asyncio.to_thread(call, "freeze", {"enabled": False}, endpoint=engine.endpoint, timeout=0.5)
                except LabError:
                    self.retire(engine)
                    self.refill(group)
                    continue
                if engine.state != "checking" or engine.process.returncode is not None:
                    continue
                engine.state = "leased"
                engine.was_leased = True
                self.refill(group)
                self.notify()
                return engine.metadata()
            remaining = deadline - time.monotonic()
            if remaining <= 0 or (group.error and group.launch is None and group.building is None):
                break
            try:
                await asyncio.wait_for(changed.wait(), remaining)
            except TimeoutError:
                break
        suffix = f": {group.error}" if group.error else "; check lab pool status or retry with --wait"
        raise PoolError(f"No ready engine in registration set {group.name}{suffix}")

    async def dispatch(self, command, args):
        if command == "pool_status":
            return self.status()
        if self.stop.is_set():
            raise PoolError("Lab pool is stopping")
        if command == "pool_warm":
            return self.warm(args)
        if command == "pool_drain":
            name = set_name(args)
            group = self.groups.get(name)
            if group is None:
                raise PoolError(f"Unknown registration set: {name}")
            group.target = 0
            for engine in self.engines.values():
                if engine.group is group and engine.state != "leased":
                    self.retire(engine)
            self.notify()
            return self.group_status(group)
        if command == "lease":
            return await self.lease(args)
        if command == "release":
            identifier = args.get("lease_id")
            engine = self.engines.get(identifier) if isinstance(identifier, str) else None
            if engine is None or engine.state != "leased":
                raise PoolError("No active engine for that lease")
            self.retire(engine)
            return {"lease_id": engine.id, "state": "retiring", "run_dir": str(engine.directory)}
        if command == "pool_stop":
            return {"stopping": True}
        raise PoolError(f"Unknown Lab pool command: {command}")

    async def handle(self, reader, writer):
        command = None
        result = None
        try:
            try:
                args = json.loads(await asyncio.wait_for(reader.readline(), 5))
                if not isinstance(args, dict):
                    raise PoolError("Expected one JSON object")
                command = args.pop("command", None)
                result = await self.dispatch(command, args)
                reply = {"ok": True, "result": result}
            except (OSError, ValueError) as exc:
                reply = {"ok": False, "error": str(exc)}
            writer.write(json.dumps(reply).encode() + b"\n")
            await writer.drain()
        except (ConnectionError, TimeoutError):
            if command == "lease" and result:
                engine = self.engines.get(result["lease_id"])
                if engine:
                    self.retire(engine)
        finally:
            if command == "pool_stop" and result:
                self.stop.set()
                self.notify()
            writer.close()

    async def serve(self):
        for action in (signal.SIGINT, signal.SIGTERM):
            asyncio.get_running_loop().add_signal_handler(action, self.stop.set)
        listener = await asyncio.start_unix_server(self.handle, path=ENDPOINT)
        try:
            await self.stop.wait()
            self.notify()
            for group in self.groups.values():
                if group.retry:
                    group.retry.cancel()
            for engine in self.engines.values():
                self.retire(engine)
            await asyncio.gather(*self.tasks, return_exceptions=True)
            for group in self.groups.values():
                if group.launch:
                    await asyncio.to_thread(shutil.rmtree, group.launch.directory)
        finally:
            listener.close()
            await listener.wait_closed()
            ENDPOINT.unlink(missing_ok=True)


async def stop_process(process):
    if process.returncode is None:
        try:
            process.terminate()
        except ProcessLookupError:
            pass
        try:
            await asyncio.wait_for(process.wait(), 8)
        except TimeoutError:
            try:
                process.kill()
            except ProcessLookupError:
                pass
            await process.wait()


def main():
    with (POOL / "lock").open("a") as lock:
        try:
            fcntl.flock(lock, fcntl.LOCK_EX | fcntl.LOCK_NB)
        except BlockingIOError:
            return
        if ENDPOINT.exists() or ENDPOINT.is_symlink():
            if not stat.S_ISSOCK(ENDPOINT.lstat().st_mode):
                raise PoolError(f"Refusing to replace a non-socket file: {ENDPOINT}")
            ENDPOINT.unlink()
        asyncio.run(Supervisor().serve())


if __name__ == "__main__":
    main()
