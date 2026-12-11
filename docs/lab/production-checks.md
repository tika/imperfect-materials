# Production checks

`runClient` in the dev environment is not how players run the mod. Players run a dedicated server
that has no client classes, a jar built by `./gradlew jar` (not class folders), a real NeoForge
install, and config files they have edited. These three checks cover those differences.

| Task | Time | Runs in |
|------|------|---------|
| `labClientRefs` | about 1 s | `check` (so `build`) and CI |
| `labServerSmoke` | about 15 s (2 boots) | CI job `production-checks` |
| `labReleasedJar` | about 10 s, plus about 1 min for the first install | CI job `production-checks` |

The Gradle setup is in `gradle/lab-production.gradle`, applied from `build.gradle`. The check
programs are plain Java 25 programs in `tools/lab-production/src/lab/` and need no extra dependencies.

## 1. `labClientRefs`: client classes on the server

```
./gradlew labClientRefs
```

**What it catches:** a class that can load on a dedicated server and refers to a client-only class.
On a server, the JVM then throws `NoClassDefFoundError` (or the loader refuses the class) the first
time that code runs. Often that is not during boot but when a player right-clicks a block. The dev
server does not catch this reliably, because the dev classpath contains the client classes.

**How it works:** it reads `build/classes/java/main` with the JDK's `java.lang.classfile` API. It
checks superclasses, interfaces, field and method types, every instruction (including lambdas and
method references) and, as a safety net, the constant pool. A reference fails the check when it
points to:

- `net.minecraft.client.*`, `com.mojang.blaze3d.*`, `com.mojang.realmsclient.*`,
  `net.neoforged.neoforge.client.*` or `org.lwjgl.*`
- one of the mod's own client-only classes. Calling a client-only class from common code is the
  same bug one step removed.

These classes are treated as client-only by design and may refer to anything:

- classes annotated `@Mod(dist = Dist.CLIENT)` or `@EventBusSubscriber(value = Dist.CLIENT)`.
  These are detected automatically; today they are `ImperfectMaterialsClient` and `OrePocketModels`.
- classes nested in such a class (for example `OrePocketModels$OreModel`)
- classes in `tools/lab-production/client-allowlist.txt`. Each entry must give a reason, and an
  entry for a class that no longer exists fails the check. Today the file lists only
  `ImperfectMaterialsJei`, which only JEI loads, from its client-side `@JeiPlugin` scan.

`registry/ClientEvents` is not client-only, despite its name. Its `@EventBusSubscriber` has no
`Dist`, so it also loads on servers. That is fine today because `ItemTooltipEvent` is in a common
package, but the check will catch it if a client-only class is ever added to it.

**What it misses:** reflection with string class names, client classes reached only through other
libraries, and `@OnlyIn`-stripped members of vanilla classes. The boot checks below cover part of
this.

## 2. `labServerSmoke`: dev dedicated server, headless

```
./gradlew labServerSmoke              # default timeout 300 s to reach "Done"
./gradlew labServerSmoke -PlabTimeout=120
```

**What it does:** it uses its own MDG run, `labServer` (a `server()` run with `--nogui`, game
directory `build/lab/server-smoke/game`, and no IDE run configuration). For each config variant it:

1. Deletes the game directory and writes `eula.txt` (`eula=true`) and `server.properties` with a
   free port, `online-mode=false`, and RCON and query turned off. Both smoke tasks set
   `use-native-transport=false` so they exercise the Java network transport on every CI host.
   This also avoids a Linux logging appender error when Minecraft probes the macOS/BSD transport.
2. Writes the variant's config file.
3. Launches the server with MDG's generated `build/moddev/runLabServer.sh`.
4. Waits for `Done (`, sends `stop` on stdin, and waits up to 60 s for the server to exit.
5. Fails if:
   - `Done` does not appear before the timeout (the process tree is then killed)
   - the server exits early or with a non-zero code
   - any line is logged at `ERROR` or `FATAL`, or any exception headline, `Caused by:` or stack
     frame appears
   - a file is written to `crash-reports/`

Lines matching `tools/lab-production/log-ignore.txt` are exempt, along with the stack frames under
them. Every entry needs a reason. There is one entry today: an intermittent
`NoSuchFileException: .../config/<name>.new.tmp.toml` from night-config's file watcher. On macOS, the
JDK's polling watch service can stat FML's temporary config file after it has already been renamed.
That is harmless and does not come from our mod. Apart from that, a normal boot logs no errors.

The console log, `logs/`, `crash-reports/` and `config/` for each variant are copied to
`build/lab/server-smoke/reports/<variant>/`.

**What it catches:** exceptions during construction, registration, common setup, data loading
(recipes, loot modifiers, worldgen features, biome modifiers, tags), spawn chunk generation and
server shutdown, all with `Dist.DEDICATED_SERVER`.

### Config toggles

I went through each boolean option in `Config.java` (the spec is registered as
`ModConfig.Type.LOCAL`, file `config/impmat-local.toml`):

| Option | Read in | Side | Boots |
|--------|---------|------|-------|
| `logDirtBlock` | `ImperfectMaterials.commonSetup` | common, so it runs on servers | `true` and `false` |
| `technicalTooltips` | `ClientEvents.onTooltip` (`ItemTooltipEvent`) | in practice client-only, because tooltips are only built on the client | skipped |

So `labServerSmoke` runs twice: `logDirtBlock-true` and `logDirtBlock-false`. Each variant also
checks that the toggle took effect. `DIRT BLOCK >> minecraft:dirt` must appear in `latest.log` when
the option is true and must not appear when it is false. Testing `technicalTooltips` needs a client
run (see "Not covered yet").

The config file holds only the toggled key, so FML logs one `WARN` ("... is not correct.
Correcting") and fills in the defaults for the other keys. That is expected and does not fail the
check.

To add a toggle, add `optionName: 'a log line that only appears when it is true'` to
`labServerToggles` in `gradle/lab-production.gradle`. Non-boolean options (`magicNumber`, `items`,
...) are not varied.

## 3. `labReleasedJar`: the built jar on a real NeoForge server

```
./gradlew labReleasedJar
```

**What it does:**

1. Builds the jar with the `jar` task (`build/libs/impmat-<version>.jar`).
2. On the first run, downloads
   `https://maven.neoforged.net/releases/net/neoforged/neoforge/<neo_version>/neoforge-<neo_version>-installer.jar`.
   This is the official NeoForged maven URL pattern from
   <https://docs.neoforged.net/user/docs/server/>. It then checks the file against the published
   `.sha1` and runs `java -jar installer.jar --install-server <dir>` (the flag comes from the
   installer's `--help`). The install is cached in `build/lab/prod-server-cache/neoforge-<version>/`
   and reused until you delete it. Changing `neo_version` installs into a new directory.
3. Creates a fresh `build/lab/released-jar/game/`. `libraries/` is a symlink to the cache. It copies
   `run.sh` and `user_jvm_args.txt`, puts only our jar in `mods/`, and writes `eula=true`.
4. Launches the server exactly as the installer's `run.sh` does:
   `java @user_jvm_args.txt @libraries/net/neoforged/neoforge/<version>/unix_args.txt nogui`.
   It uses the Gradle Java 25 toolchain.
5. Waits for `Done`, sends `stop`, and fails on the same conditions as `labServerSmoke`. Reports are
   in `build/lab/released-jar/reports/default/`.

**What it catches beyond the dev boot:** problems that only the packaged jar has. Examples:
resources or `neoforge.mods.toml` placeholders that are not packaged or not expanded, wrong version
ranges for the published NeoForge build, Jar-in-Jar or module problems, and a hard dependency on a
dev-only mod. JEI is on the dev runtime classpath but not on this server.

## Proving the checks fail

The checks were planted with failures once (see the final report). To repeat:

- **Check 1:** add a common class with `() -> net.minecraft.client.Minecraft.getInstance()`.
  Expected: `me.swpie.impat.foundation.LabPlantedBadRef (method lambda$plant$0) -> net.minecraft.client.Minecraft`.
- **Checks 2 and 3:** throw an exception at the start of the `ImperfectMaterials` constructor.
  Expected: both fail with `server exited before 'Done ('`, the
  `FMLModContainer ... Failed to create mod instance` error line, the exception, and a crash report.
- **Timeout:** `./gradlew labServerSmoke -PlabTimeout=3`. Expected:
  `no 'Done (' line within 3s; killed the server`.

## CI

`.github/workflows/build.yml` keeps the `build` job unchanged; it already runs `labClientRefs` via
`check`. It adds a `production-checks` job (`needs: build`, ubuntu, Temurin 25) that:

- runs `labClientRefs`, `labServerSmoke` and `labReleasedJar` as separate steps
- caches `build/lab/prod-server-cache` with `actions/cache`, keyed on `gradle.properties`
- uploads the report directories and the installer log as the `production-check-logs` artifact
  when a step fails

## Not covered yet

| Gap | Why it matters | What it would need |
|-----|----------------|--------------------|
| Singleplayer / integrated server | Client and server run in one JVM, the client config (`technicalTooltips`, item decorations, the `OrePocketModels` baking) is read, and there is the integrated-server handshake. Most players play this way. | A client run on CI. That needs a virtual display (`xvfb-run`) and software GL (Mesa llvmpipe), or a NeoForge client GameTest run. Plus an automated "create world, wait for the first tick, quit" step, for example a small dev-only mod or the existing `assetClient` probe port in `build.gradle`. On macOS it needs a real display session. |
| Old-save migration | Renamed or removed registry IDs (`example_block` is now an alias of `assay_block` for this reason), changed data components (`GradeStacks`) and block-entity NBT. These lose items or crash chunk loading in existing worlds. | A small committed world saved with an earlier release, containing placed machines, graded ingots in chests and generated ore. A boot variant copies it in as `world/`, forces those chunks to load (`/forceload` or a spawn radius) and fails on `ERROR`, missing-registry warnings or data-fixer errors. It needs a new fixture world for each breaking release. |
| Other mods and shader packs | Loot-modifier and biome-modifier conflicts, mixin clashes, other ore and worldgen mods, Iris/Oculus with our custom block models (`DelegateBlockStateModel`) | A pinned modpack list (Modrinth or CurseForge IDs and versions) downloaded into `mods/` for a released-jar variant. Shader packs only matter on the client, so they need the client run above with GPU or Mesa rendering. |
| Datapack overrides | Servers ship datapacks that replace our recipes, loot tables, `copper_samples` loot modifier, worldgen features or tags. Our code may assume those exist or have a certain shape. | Fixture datapacks in `world/datapacks/` (one that removes or empties each JSON file we ship, and one that overrides a tag), booted as extra variants, plus a GameTest or `/reload` step to run the code paths that read them. |
| Long-running and in-game behaviour | Boot only covers startup and shutdown. Ticking machines, chunk generation away from spawn and player interaction are not run. | The existing `gameTestServer` run for behaviour. A timed `labServerSmoke` variant (for example running `/tick sprint` and a pre-generation command before `stop`) for soak testing. |
| Windows launcher | `labServerSmoke` uses `/bin/sh`, and `labReleasedJar` symlinks `libraries/`. It falls back to copying, and uses `win_args.txt` on Windows, but has not been run on Windows. | A `windows-latest` CI leg, and `cmd /c` for the dev launch script. |
