# Persistent Lab engine

Start the dedicated development server in one terminal:

```sh
./gradlew runLabEngine -Plab.acceptEula=true
```

Use `-Plab.acceptEula=true` only if you accept the [Minecraft EULA](https://www.minecraft.net/eula). The flag writes `eula=true` to the engine's own game directory; subsequent starts can omit it. The world and server settings persist in `run/lab-engine/`. The initial game listener binds to loopback on an automatically allocated port. The engine requires macOS or Linux and needs `pause-when-empty-seconds=0` to keep ticking without players.

## CLI

From a second terminal, use Python 3.9 or newer:

```sh
python3 tools/lab-engine/lab.py status
python3 tools/lab-engine/lab.py run assay_and_chest --wait
python3 tools/lab-engine/lab.py timeline --limit 20
```

`run` starts a scenario from `lab/scenarios/`, or one of its probe runs as `<scenario>/<probe>` (see [rules.md](rules.md) for the always-on rules and probes). It returns its dimension and absolute structure origin. `--wait` waits for a pass/fail result and exits nonzero on failure. To advance an active scenario by hand, start it without `--wait`:

```sh
python3 tools/lab-engine/lab.py freeze
python3 tools/lab-engine/lab.py run assay_and_chest
python3 tools/lab-engine/lab.py step 10
python3 tools/lab-engine/lab.py sprint 300
python3 tools/lab-engine/lab.py status
python3 tools/lab-engine/lab.py thaw
```

`step` requires a frozen world and leaves it frozen. `sprint` uses the server's fast tick loop and restores the prior freeze state. Tick counts apply to world simulation; connections and commands still work while frozen. A running world resumes ordinary ticks immediately after a sprint. The engine supports one scenario at a time and uses a reserved GameTest arena near the overworld origin. Avoid running vanilla `/test` or `/tick` commands concurrently with the engine. Scenario definitions are loaded at startup; restart to pick up JSON edits.

```sh
python3 tools/lab-engine/lab.py block 3 -50 2
python3 tools/lab-engine/lab.py block-entity 3 -50 2 --dimension minecraft:overworld
python3 tools/lab-engine/lab.py entity UUID_OR_NUMERIC_ID
```

Inspection coordinates are absolute. `block` includes the registry ID, all state properties, and saved block entity data (or `null`). `block-entity` returns the saved block entity data alone with its position metadata. Positions can load or generate chunks. `entity` inspects a loaded entity's saved data in the selected dimension. NBT is projected onto JSON values; integer/byte and typed-array distinctions are lost.

`timeline` pages the latest run with an event `offset` and `limit`; pass the returned `next_offset` to continue. While a scenario is running, `live` is true and the response includes the events recorded so far. To follow a live run after reaching the current end, advance the offset by the number of events returned. Completed artifacts are written to `build/lab/engine-runs/<scenario>/`.

## Updating a running server

For server data resources, update the development resource directory and then apply the same pack discovery and reload as `/reload`:

```sh
./gradlew processResources
python3 tools/lab-engine/lab.py reload
```

For enhanced class redefinition, start `runLabEngine` with a [JetBrains Runtime 25 SDK](https://github.com/JetBrains/JetBrainsRuntime/releases):

```sh
./gradlew runLabEngine -Plab.jbr=true -Porg.gradle.java.installations.paths=/absolute/path/to/jbr/home
```

On macOS the JBR home is the bundle's `Contents/Home`. With `-Plab.jbr=true`, Gradle selects JBR 25 for the engine and passes `-XX:+AllowEnhancedClassRedefinition`. The startup agent works with unmodified JDKs for ordinary method-body changes as well. Compile the edit, then explicitly name the already loaded mod classes to redefine:

```sh
./gradlew compileJava
python3 tools/lab-engine/lab.py hotswap me.swpie.impat.foundation.utils.MaterialGrade
```

One request redefines the listed classes from the main source set's Java output together. On JBR, adding or removing fields and methods is supported where the VM accepts the class change. New fields on existing objects start at their default values; existing static or instance initializers do not rerun. Registration, inheritance, enum-constant, Java agent, mixin, or class-loading changes should be handled by restarting the engine. Both reload and hot swap require no active scenario.

## Warm engine pool

For fast, disposable servers grouped by registration set, start a background pool supervisor:

```sh
python3 tools/lab-engine/lab.py pool warm --size 2 --accept-eula
python3 tools/lab-engine/lab.py lease --wait
python3 tools/lab-engine/lab.py --socket /path/to/leased/lab.sock status
python3 tools/lab-engine/lab.py release LEASE_ID
```

Each pooled engine runs in an isolated directory under `run/lp/` with `pause-when-empty-seconds=0`, loopback binding, and `online-mode=false`. Standby engines start frozen at tick 0 so idle engines do not drift `game_time` or burn CPU; `lease` returns a ready engine in under a second (thawed by default, or still frozen at tick 0 with `--frozen`) and immediately refills the registration set in the background. Pass `--registration-set NAME` to keep engines with different mod registrations separate, `--jbr-home /path/to/jbr25` (or set `LAB_JBR_HOME`) to boot a set on JetBrains Runtime 25 with `-XX:+AllowEnhancedClassRedefinition`, `pool status` to inspect standby and leased engines, `pool drain` to retire a set's standby engines, and `pool stop` to shut down the supervisor and all engines. Both `hotswap` and `reload` work against a leased engine via `--socket` (or `socket` in MCP): `hotswap` reads freshly compiled classes from `build/classes/java/main`, and `reload` refreshes that engine's private copy of `build/resources/main/data` without mutating other engines.

## MCP and socket

Configure an MCP client for stdio with `python3` as the command and `/absolute/path/to/imperfect-materials/tools/lab-engine/mcp.py` as its argument. Start the engine or warm a pool separately. The wrapper exposes `lab_status`, `lab_run`, `lab_freeze`, `lab_step`, `lab_sprint`, `lab_block`, `lab_block_entity`, `lab_entity`, `lab_timeline`, `lab_reload`, `lab_hotswap`, `lab_frame`, `lab_lease`, `lab_release`, `lab_pool_warm`, `lab_pool_status`, `lab_pool_drain`, and `lab_pool_stop`. See [rendering.md](rendering.md) for `lab_frame`.

The CLI and wrapper connect to `run/lab-engine/control/lab.sock`. `LAB_SOCKET` overrides the client path, and the CLI accepts `--socket`. The socket directory is owner-only (`0700`). `status` reports the actual Minecraft TCP endpoint as `game_address`, including when the server asked the OS for a free port. The wire format is one UTF-8 JSON object ending in a newline per connection, with `command` and the corresponding tool's arguments as top-level fields. The response is one JSON line: `{"ok":true,"result":{...}}` or `{"ok":false,"error":"..."}`. A disconnected client does not cancel an operation already submitted to the server.
