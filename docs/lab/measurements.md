# Lab spike: measurements

Measured on 2026-12-11 for the agent tooling design (the Lab). This was a set of time-boxed experiments, not a feature build. Each number below was measured unless a row says otherwise. Scripts are in `tools/lab-spike/`.

## Machine

| | |
|---|---|
| CPU | Apple M3 Max, arm64. 14 cores: 10 performance and 4 efficiency |
| RAM | 36 GiB |
| OS | macOS 27.2.1 (build 26B131), Darwin 27.2.0 |
| Gradle | 9.2.1 wrapper. The daemon runs on Oracle JDK 21.0.9 with `-Xmx1G`. Configuration cache and build cache are on (`gradle.properties`) |
| Game JDK (default) | Eclipse Temurin 25.0.5.1+2, auto-provisioned by the Gradle toolchain (foojay) into `~/.gradle/jdks` |
| JetBrains Runtime | JBRSDK 25.0.5.1 b635.117, osx-aarch64 (`JBR-25.0.5.1+1-635.117-nomod`). Downloaded to `/tmp/labspike/jbr` |
| Zulu CRaC (macOS) | Azul Zulu 25.38.201-ca-crac, JDK 25.0.5.1+2, macosx_aarch64. Downloaded to `/tmp/labspike/zulu` |
| Zulu CRaC (Linux) | Azul Zulu 25.38.201-ca-crac, JDK 25.0.5.1+2, linux_aarch64. Ran in an OrbStack container (Linux 7.2.12, aarch64, debian:bookworm-slim) |
| Stack | Minecraft 26.3, NeoForge 26.3.0.103, FML 12.0.12, ModDevGradle 2.0.148, plus JEI and the impmat mod |

**Noise warning.** Other agent sessions were building and running servers in sibling worktrees during the whole spike. Load average was between 3 and 12, and those sessions shared a Gradle daemon and NeoForm cache locks with this one. Outliers in the tables come from that contention, and the medians are the numbers to trust. The server world is small: a fresh default world, 2 to 3 MB on disk, with no players connected.

## Results

| Measurement | Result | Method | Notes |
|---|---|---|---|
| Cold `./gradlew runServer`, first run | **195.9 s** to `Done (` | `time_boot.py` timestamps every output line from launch to `Done (` | Empty Gradle cache in this worktree: configuration about 94 s (dependency resolution and Temurin 25 provisioning), then `createMinecraftArtifacts`, 5149 assets (465 MiB) and `compileJava`. The server JVM itself took about 6 s. NeoForm decompile and patch were served from a shared cache after waiting on a lock held by a concurrent build, so a truly isolated cold run would be longer. `Done (1.394s)` includes world creation |
| Warm `./gradlew runServer` (3 runs) | **median 5.87 s**, range 5.77–8.58 | Same script, configuration cache reused | A fourth capture run took 6.07 s. Gradle's share (configuration-cache reuse plus up-to-date checks) is about 0.4–0.7 s, the same as a no-op `compileJava` |
| JVM-only boot, launched directly (Temurin) | **median 5.42 s**, range 5.34–6.35 (n=7) | `run_server_direct.sh` replays the JVM command line captured from Gradle (`ps -ww`), with no Gradle | Phases: JVM start to the FML entrypoint 0.35 s, mod loading and registries to `Starting minecraft server` about 4.9 s, then level prep to `Done` about 0.35 s (`Done (0.2s)`). Nine more direct boots in the memory runs took 5.29–6.04 s, plus one contended outlier at 11.0 s |
| JVM-only boot, JBR with `-XX:+AllowEnhancedClassRedefinition` | median 5.34 s (5.21–5.47, n=3) | Interleaved with JBR without the flag (median 5.36) and Temurin (median 5.39) | No measurable boot cost from the flag. One earlier JBR boot took 10.2 s while other servers were booting at the same time |
| `/reload` on a running server | **median 0.217 s**, range 0.190–0.259 (n=6). The very first reload took 0.287 s | RCON round trip with `tools/lab-spike/rcon.py` | The RCON reply arrives after the reload has been applied: the main-thread `RecipePriorityManager` log line comes first. The data is vanilla plus impmat plus JEI (1866 advancements) |
| Memory, default heap (max 9 GiB = 1/4 of RAM) | RSS **875–900 MB** at Done+2 s and Done+60 s. Heap committed 536–560 MB, heap used 355–463 MB | `mem_probe.sh`: `ps rss` plus `jcmd GC.heap_info` | Live set after a forced full GC: **150–157 MB**. A server that had run seven `/reload`s reached 1625 MB RSS with 1280 MB committed heap |
| Memory, `-Xmx1G` | RSS 805 MB, committed 461 MB | same | ticks at 20 TPS |
| Memory, `-Xmx768m` | RSS 641–686 MB | same | ticks |
| Memory, `-Xmx512m` | RSS **620 MB**, committed 279 MB | same | ticks |
| Memory, `-Xmx384m` | RSS 256–603 MB | same | ticks. The 256 MB sample is a macOS RSS artefact (compressed pages), not real savings |
| Memory, `-Xmx256m` | RSS 581–587 MB | same | ticks |
| Memory, `-Xmx192m` | RSS 524 MB | same | ticks |
| Memory, `-Xmx160m` | RSS **490 MB** | same | **Lowest heap that boots and ticks** (gametime advanced 101 ticks in 5 s, no "Can't keep up") |
| Memory, `-Xmx128m` | **Fails** | same | Hung during mod loading: `java.lang.OutOfMemoryError: Java heap space`, old gen 99.6 %, 535 full GCs, never reached `Done`. Killed after 5 minutes |
| Idle CPU of a ticking server, no players | 0.62 s of CPU in 40 s, about **1.6 % of one core** | `ps -o time` delta at `-Xmx512m` with `pause-when-empty-seconds=0` | By default a dedicated server **stops ticking after 60 s with no players** (`pause-when-empty-seconds=60`). My first tick checks showed gametime frozen because of it. Engines that must keep simulating need that property set to 0 |
| Incremental `compileJava` after a one-line method-body edit | **median 0.94 s**, range 0.92–1.00 (n=5) | `compile_latency.sh`: writes a new random constant in `MaterialGrade.fromPurity`, runs `./gradlew -q compileJava`, restores the file | Each edit is unique so the build cache can't serve it. Reverting to a previously seen state is a build-cache hit at 0.46–0.48 s |
| Same with `--no-configuration-cache` | median 0.97 s (0.95–0.99, n=5) | same | Configuration cache saves only about 0.05 s here; configuration is cheap once warm |
| Same with `--no-build-cache` | median 0.81 s (0.79–0.81, n=3) | same | Skipping the cache store makes it faster. A no-op `compileJava` takes 0.41–0.58 s, which is mostly the wrapper and daemon round trip |
| `processResources` after editing a data JSON | median 0.47 s (0.45–0.54, n=4) | edited `data/impmat/recipe/zinc_ingot_from_blasting.json`, then restored it | Copy only; the server still needs `/reload` |
| Hot swap, JBR: method body | **worked**. `redefineClasses` 90 ms, attach plus agent load 150–250 ms | Agent in `tools/lab-spike/hotswap` attached with the Attach API to a server running on JBR with `-XX:+AllowEnhancedClassRedefinition` | `MaterialGrade.fromPurity(1.0)` returned `S` before and `A` after |
| Hot swap, JBR: add static field | **worked**, 96 ms | same | The new field is zero or null: static initialisers do not re-run |
| Hot swap, JBR: add method | **worked**, 92 ms | same | The new `labProbe()` was callable. The same redefinition removed the field added earlier, which also worked |
| Hot swap, JBR: add instance and static field to a block entity (`TripHammerEntity`) | **worked**, 99 ms | same | `labStatic=null`. Field initialisers (`= 7`) do not run for existing instances. The server kept ticking |
| Hot swap, stock Temurin 25: method body | worked, 23.5 ms | same agent | baseline |
| Hot swap, stock Temurin 25: add field or method | **failed** | same | `java.lang.UnsupportedOperationException: class redefinition failed: attempted to change the schema (add/remove fields)` and `... attempted to add a method` |
| CRaC on macOS | **No real checkpoint is possible** | Zulu CRaC macOS: `-XX:CRaCCheckpointTo=...`, then `jcmd <pid> JDK.checkpoint` | The only engine in `lib/` is `libsimengine.dylib`; `criuengine`, `warp` and `pauseengine` all fail with `Cannot find CRaC engine`. simengine still runs the JDK's resource checks; the blockers are listed under finding 6 |
| CRaC on Linux (container), warp checkpoint | **succeeded**. `jcmd` returned in 1.3 s; warp itself took 0.59 s; image 394–431 MB | `crac_linux.sh`: same classpath, `-XX:CRaCEngine=warp`, resource policy (files `reopen` or `ignore`, sockets `close`) | No privileges needed |
| CRaC on Linux, warp restore | Server answered a console command **0.19–0.20 s** after `docker run` (n=3; a bare `docker run` takes 0.18 s). **The restored process is broken** | `crac_restore.py` | With files set to `ignore`: `IOException: Bad file descriptor` on the log appenders, and `NoClassDefFoundError: net/minecraft/server/ConsoleInput` and `ClientboundPlayerInfoUpdatePacket`, because the jar file handles were not restored. With files set to `reopen`: `RestoreException`, `UnsupportedOperationException at sun.nio.ch.FileChannelImpl$1.reopenAfterRestore` (FML's jar channels can't be reopened) |
| CRaC on Linux, CRIU checkpoint (`--privileged`) | First attempt failed: `Error (criu/file-lock.c:111): Some file locks are hold by dumping tasks!` (the `world/session.lock` flock). With `-XX:CRaCEngineOptions=args=--file-locks` it **succeeded** in about 1.2 s; image 417–419 MB | `crac_linux.sh ... criuengine --privileged` | |
| CRaC on Linux, CRIU restore | **1 of 4 healthy**: answered `time query gametime` 0.19 s after `docker run` | `crac_restore.py`, `DOCKER_EXTRA=--privileged` | The 2nd and 3rd restores failed with `File .../logs/latest.log has bad size 12631 (expect 11095)`, because CRIU validates file sizes and the first restore had appended to the log. The 4th, restored from a pristine copy of the run directory, failed with `Can't open file .../build/moddev/artifacts/minecraft-patched-26.3.0.103.jar on restore: No such file or directory` on the bind mount. The 1-hour time box ran out here |
| `runGameTestServer` with no mod tests | 6.09 s, exit 0, **no crash** | timed `./gradlew runGameTestServer` | Vanilla 26.3 registers a built-in `minecraft:always_pass` test instance, so "no tests" still runs one test and passes |
| `runGameTestServer` with one trivial mod gametest | **median 6.06 s** (5.82–6.16, n=3 warm). The first run, which also compiled the test, took 7.47 s | Throwaway `RegisterGameTestsEvent` test using `BuiltinTestFunctions.ALWAYS_PASS` and the vanilla `igloo/top` structure. **Deleted afterwards** | Running the tests takes under 1 s; the rest is boot |

## Findings

### 5. JetBrains Runtime hot swap

- **A JBR for Java 25 exists for this machine.**
  - The [foojay query](https://api.foojay.io/disco/v3.0/packages?version=25&distribution=jetbrains&operating_system=macos&architecture=aarch64) lists only `jbrsdk_jcef-25-osx-aarch64-b176.4` and `b176.2`, which are old.
  - [JetBrains' GitHub releases](https://github.com/JetBrains/JetBrainsRuntime/releases) (checked with `gh release list` and `gh release view jbr-release-25.0.5.1b635.117`) has newer builds. The latest is **25.0.5.1 b635.117** (2026-12-06), with a `jbrsdk-25.0.5.1-osx-aarch64-b635.117.tar.gz` asset. I used that one; its SHA-512 matched the published checksum.
- **The flag is supported.** `-XX:+PrintFlagsFinal` shows `AllowEnhancedClassRedefinition` (default false) and `HotswapAgent = disabled`.
- **All four redefinition cases worked on JBR.** On stock Temurin, only the method-body change worked; the exact errors are in the table.
- **Cost.** The flag had no measurable boot cost: median 5.34 s against 5.36 s without it and 5.39 s on Temurin. One redefinition costs about 90–115 ms plus about 150 ms to attach, against 23 ms on Temurin.
- **How it was run.** The server ran on JBR with the captured JVM command line and an extra `-XX:+EnableDynamicAgentLoading`, so no build file changed. The agent (`tools/lab-spike/hotswap`) attaches with `VirtualMachine.attach(pid).loadAgent(...)`, finds the class among `Instrumentation.getAllLoadedClasses()` and calls `redefineClasses` with bytes compiled by `javac` outside the repo. This worked even though FML loads mod classes through its own class loader.
- **Caveats for the Lab:**
  - New static and instance fields come up zero or null. Initialisers and `<clinit>` do not re-run.
  - Anything already registered, such as blocks, items, codecs and event listeners, keeps its old objects. Hot swap changes code, not registrations.
  - I did not try changing a superclass, an interface or an enum constant set.
  - [HotswapAgent](https://cdn.jsdelivr.net/gh/hotswapprojects/hotswapagent@master/README.md) (`-XX:HotswapAgent=...`) is the usual add-on for re-running initialisers. It was not tried.

### 6. CRaC

- **Builds.**
  - The foojay `feature=crac` query returns **Azul Zulu 25.0.5.1 CRaC** (`zulu25.38.201-ca-crac-jdk25.0.5.1`) for macOS aarch64 and x64, and for Linux aarch64 and x64 (glibc and musl, tar.gz, deb and rpm).
  - The same query for `distribution=liberica` returned nothing for any OS or architecture. I did not check BellSoft's own site, so a Liberica CRaC 25 build may exist outside foojay.
- **macOS is test-only.** The macOS build ships only `simengine`, so there is no real checkpoint on this machine.
  - [Azul's CRaC engines page](https://docs.azul.com/core/crac/crac-engines) says the CRIU engine is "only available in Azul Zulu". Warp runs on Linux x86_64 and ARM 64-bit and needs no privileges. `simengine` (Linux, Windows, macOS) does "a checkpoint immediately followed by a restore ... in the same process" and can't be used with `-XX:CRaCRestoreFrom`.
  - [JDK-8346765](https://bugs.openjdk.org/browse/JDK-8346765) records the change that made simengine the default on macOS and Windows.
- **What blocks a checkpoint.** On macOS, `jcmd <pid> JDK.checkpoint` against the booted server failed in 0.5 s with `jdk.internal.crac.mirror.CheckpointException`. The server kept running. The suppressed causes were:
  - `CheckpointOpenFileException` on the region files `./world/dimensions/minecraft/overworld/region/r.*.mca` (4 files), `./world/session.lock`, `logs/latest.log` and `logs/debug.log`.
  - `CheckpointOpenSocketException` on `sun.nio.ch.DatagramChannelImpl` (the NeoForge `DedicatedLanServerPinger` UDP socket), on the RCON listener `Socket[addr=/0.0.0.0,port=0,localport=25622]`, and on an outbound `Socket[addr=api.minecraftservices.com/...:443]` that was still open shortly after boot.
  - The Netty game listener was **not** listed. On macOS it uses native kqueue file descriptors, which the JDK-level check can't see. On Linux without the epoll native library it showed up as `ServerSocketChannelImpl`.
- **Linux test.** I started the user's OrbStack temporarily and stopped it again afterwards. Starting it also auto-started two of the user's existing containers, which stopped again with OrbStack. Resource policies (`-Djdk.crac.resource-policies`, [crac.org fd-policies](https://crac.org/reference/fd-policies/)) let the checkpoint proceed: files `reopen` or `ignore`, sockets `close`.
  - Warp checkpointed in 0.6 s, and its restore reached a responsive console in about 0.2 s. **The restored server was not healthy**, because warp did not restore the jar and log file handles; see the table.
  - CRIU needed `--privileged` and `-XX:CRaCEngineOptions=args=--file-locks`. One restore was healthy and responded in 0.19 s.
  - Repeated restores failed on CRIU's file validation: a changed log size, and a jar path on a bind mount.
- **What a working Linux setup needs:**
  - **Checkpoint before the world opens.** Use a checkpoint hook (an `org.crac` `Resource`) after registries are frozen but before level load. That avoids the region files, `session.lock` and the listening sockets entirely. Level prep is only about 0.3 s of a 5.4 s boot, so almost all of the saving remains.
  - **Have FML participate.** FML's jar channels, the JiJ cache jars and the log4j file appenders must close before the checkpoint and reopen after restore. Alternatively, eagerly load every class before the checkpoint. Today `FileChannelImpl` reopen throws `UnsupportedOperationException`.
  - **Give every restore a pristine copy** of the run directory and logs: a copy-on-write clone or an overlay. Use stable paths that are not bind mounts, or a `--root` for CRIU.
  - **Pick an engine.** CRIU needs `CAP_CHECKPOINT_RESTORE` and `CAP_SYS_PTRACE`, or `--privileged`. Warp needs nothing but did not restore file descriptors here.
  - **Account for the image.** At default heap it is about 400 MB per checkpoint and reflects the heap at checkpoint time. Take the checkpoint with a small `-Xmx` or after a full GC (the live set is about 150 MB).
  - **Expect a catch-up burst.** After restore the server logs `Can't keep up! ... 22347ms or 446 ticks behind`, because wall time moved on since the checkpoint.

### 7. Is one JDK possible?

**No. No single JDK 25 build I found offers both.**
- JBR 25 has `AllowEnhancedClassRedefinition` and no CRaC flags; `-XX:+PrintFlagsFinal` lists no CRaC options.
- Zulu CRaC 25 has the CRaC flags (`CRaCCheckpointTo`, `CRaCEngine`, `CRaCRestoreFrom` and others) but no `AllowEnhancedClassRedefinition` in `-XX:+PrintFlagsFinal`.
- Foojay lists `crac` builds only for Zulu.

The two features also pull in opposite directions. Enhanced redefinition mutates class metadata in place, and a checkpoint image freezes it, so a restore would bring back pre-swap code. Plan for two JDKs, or for one of the two features only.

### 8. Headless client

This is research only. I read the decompiled 26.3 client from the merged jar and did not launch a client.
- **Graphics.** 26.3 renders through a new abstraction, `com.mojang.renderpearl`, with **two backends**: `backend/opengl` (`GlBackend`, `GlDevice`) and `backend/vulkan` (`VulkanBackend`, `VulkanDevice`).
  - `Minecraft` picks one from the `PreferredGraphicsApi` option (`default` / `opengl` / `vulkan`). For `default`, it probes `VulkanBackend.checkBackendAvailable()` and falls back to OpenGL.
  - The launch argument `--graphicsBackend opengl|vulkan` overrides the option.
  - The LWJGL 3.4.3 dependencies include `lwjgl-vulkan`, `-vma`, `-shaderc`, `-spvc` and `-opengl`. On macOS, Vulkan goes through MoltenVK. This comes from Mojang's 26.2 snapshot post as reported by search; minecraft.net timed out when I tried to open it.
- **Windowing.** The client now uses **SDL3**, not GLFW: `lwjgl-sdl`, `SDLEventHandler`, `SDLVideo`.
  - `Window` calls `backend.createWindow(title, w, h, flags | SDL_WINDOW_HIDDEN)` and throws `IllegalStateException("Failed to create window...")` if it gets a 0 handle.
  - The GL backend loads GL through `SDL_GL_LoadLibrary` and requests a 3.3 core context. Startup therefore needs an SDL video driver, a window, and either a GL 3.3 core context or a Vulkan 1.2 device. Mojang's post asks for dynamic rendering and push descriptors.
- **Prior art:**
  - [HeadlessMC](https://github.com/headlesshq/headlessmc) "patch[es] the LWJGL library to not render anything", and its docs list fabric, forge and neoforge. That was built against GLFW and GL; whether its patch covers SDL3 and the renderpearl Vulkan path in 26.3 is **unverified**.
  - [mc-runtime-test](https://github.com/headlesshq/mc-runtime-test) claims NeoForge support for 26.1–26.3. It uses HeadlessMC plus **Xvfb**.
  - [Fabric client game tests](https://docs.fabricmc.net/develop/automatic-testing) run on `ubuntu-24.04` with `mesa-vulkan-drivers`, and use `useXVFB`, which defaults to true on Linux when `CI` is set.
  - SDL3 has an `offscreen` video driver with EGL and **Vulkan** support (`SDL_offscreenvulkan.c`, checked in [libsdl-org/SDL `src/video/offscreen`](https://github.com/libsdl-org/SDL/tree/main/src/video/offscreen)). It also has a `dummy` driver with no GL. So `SDL_VIDEO_DRIVER=offscreen` with Mesa lavapipe (Vulkan) or llvmpipe might run the client with no X server at all. **Untested.** The GL backend requests a desktop core profile, which the offscreen EGL path may not provide.
- **What "a client loop with nothing drawn" needs.** Either:
  - a real backend on a software rasteriser (Xvfb or SDL offscreen, with Mesa llvmpipe or lavapipe), which is slow but faithful; or
  - a stub `GpuBackend` and `GpuDevice` (`loadLibrary`, `createWindow`, `createDevice`, plus buffers, textures, command encoders and render passes that do nothing), injected with a mixin or coremod into `Minecraft`'s backend list, plus an SDL dummy video driver. This is a sizeable surface (the `renderpearl.api` package has about 60 types), and anything that reads back GPU state (screenshots, font atlases, texture readback) must be faked.

## Recommendation

- **(a) Warm pool, not checkpoint/restore.** A fresh dedicated server boots in about 5.4 s and idles at about 500–620 MB RSS (`-Xmx160m`–`512m`) and about 1.6 % of a core. That makes a pool of pre-booted engines cheap and works on macOS today. Real CRaC is Linux-only, has no macOS engine, and restored a healthy NeoForge server in only 1 of 4 attempts. Making it reliable needs FML and log4j cooperation and a pre-world checkpoint hook. Revisit CRaC only for Linux CI, where the 0.2 s restore would pay off.
- **(b) Use JBR 25 (25.0.5.1 b635.117) with `-XX:+AllowEnhancedClassRedefinition` for development engines.** It has no measurable boot cost, and adding fields and methods works on live mod classes. Keep Temurin 25 for Gradle, compiling and CI. No JDK has both enhanced redefinition and CRaC.
- **(c) Realistic save-to-seen latency on this machine:**
  - code: about **1.3 s** (incremental `compileJava` 0.94 s, then attach and redefine about 0.25 s);
  - data: about **0.7 s** (`processResources` 0.47 s, then `/reload` 0.22 s);
  - new registrations (blocks, items, anything in a frozen registry): about **7 s** (compile 1 s, then a fresh boot at 5.4–5.9 s), or about 1 s plus a swap if a pre-booted engine with the new classes is already waiting.

  These numbers are server-side only and don't include client asset reloads.
- **(d) About 16–24 engines per machine.** 36 GiB at about 0.6 GB RSS per engine (`-Xmx384m`–`512m`), leaving about 20 GB for macOS, the IDE, Gradle and a client. CPU is not the limit while idle. It will be once engines tick loaded chunks or run gametests (a single gametest server run takes about 6 s). Keep `pause-when-empty-seconds=0` on engines that must keep simulating. A floor of `-Xmx160m` boots but has no headroom.
- **(e) Use a real client under Xvfb on Linux for now, and treat a headless client as a later research item.** Xvfb plus Mesa is proven prior art (Fabric client game tests, mc-runtime-test, which claims NeoForge 26.1–26.3 support). A "nothing drawn" client in 26.3 means stubbing the new renderpearl GPU API and SDL3, a surface that is new and still changing with the Vulkan rollout. Try SDL3's `offscreen` driver with lavapipe first; it might remove Xvfb at low cost.

## What was not measured, or only partly

- The first cold run is not a clean cold number. Another worktree's concurrent build held the NeoForm locks, and this run reused its decompile and patch outputs.
- JVM-only boot is measured from process launch, through `time_boot.py`, to the `Done (` log line. Gradle's own share comes from the difference against the direct runs; it can't be read from the timestamps because Gradle buffers the forwarded output.
- Gradle does not forward stdin to `runServer` (MDG run task), so `stop` sent on stdin was ignored and the Gradle-launched servers were stopped by interrupting the Gradle client. All `/reload`, memory and hot-swap work used directly launched JVMs, with RCON or stdin.
- The 128 MB heap result is an observed hang with OOM in GC logs. It was not retried.
- CRaC restore health was established for one CRIU restore only. The warp restores responded but were broken.
- The headless-client findings come from reading source and docs; no client was launched.

## Reproduction

The scripts are in `tools/lab-spike/`:
- `time_boot.py` times a boot to `Done (`.
- `run_server_direct.sh` launches the server JVM without Gradle from a command line captured with `ps -ww -o command= -p <pid>`. The environment variables `JAVA`, `EXTRA` and `RUN_DIR` select the JDK, extra JVM arguments and the run directory.
- `rcon.py` is a minimal RCON client with timing.
- `mem_probe.sh` and `mem_run.sh` run the memory and heap-floor measurements.
- `compile_latency.sh` measures incremental compile latency.
- `hotswap/` contains the redefinition agent and the attacher.
- `crac_linux.sh` and `crac_restore.py` run the CRaC experiments in a container.

Downloaded JDKs and scratch files are in `/tmp/labspike` (about 2 GB) and can be deleted. `run/server.properties` was put back to its defaults (RCON off, default ports, `pause-when-empty-seconds=60`). `run/` itself was created by this spike and is gitignored.
