# Render node spike: the 26.3 client with no window on macOS

Measured 2026-12-11 on an Apple M3 Max (macOS 27.2.1), NeoForge 26.3.0.103, Temurin 25.

## Result

The real client renders frames on macOS with no window, no Dock entry and no sound. It uses SDL3's
offscreen video driver and the Vulkan backend (MoltenVK 1.4.2 with `VK_EXT_headless_surface`). No
Xvfb, Mesa or Linux container is needed on a Mac.

Run it with `./gradlew runRenderNode` (game directory `run/render-node`). The MCDev probe answers on
port 39838 with token `impmat-render`, for example:

```sh
IMPMAT_PROBE_TOKEN=impmat-render python3 tools/asset_client.py --port 39838 stage
IMPMAT_PROBE_TOKEN=impmat-render python3 tools/asset_client.py --port 39838 shot frame.png
```

The probe jar is not in the repo: copy `mcdev_probe-1.0.3.jar` into `run/render-node/mods/` (see the
README's asset client section).

## What it took

| Problem | Fix |
|---|---|
| NeoForge's early loading screen opens its own OpenGL window, which the offscreen driver cannot provide ("Could not initialize OpenGL / GLES library") | `earlyWindowControl = false` in `run/render-node/config/fml.toml` |
| `MacosUtil.disableCloseWindowMenuItem` edits the Cocoa app menu, which does not exist offscreen (NullPointerException in `Window.<init>`) | A mixin in the `impmat_render` support mod (`src/render`) skips it when `SDL_VIDEO_DRIVER=offscreen`. That mod is loaded only by `renderNode` and never enters the mod jar |
| The client played game sounds through the speakers | `ALSOFT_DRIVERS=null` and `SDL_AUDIO_DRIVER=dummy`: the log shows "OpenAL initialized on device No Output", so no audio device is opened. `soundCategory_master:0.0` in `options.txt` as a second layer. Sound events still happen in the game, so they can be recorded |

OpenGL is not available offscreen on macOS (SDL's offscreen driver needs EGL), so render nodes on a
Mac use Vulkan. On Linux the same run should work with Mesa's software Vulkan (lavapipe); untested.

## Numbers

| | |
|---|---|
| Launch to title screen, probe answering (warm Gradle) | about 8 s |
| Stage the asset scene (flat world, three blocks) | 6 s |
| Screenshot (854 × 480) | under 1 s |
| Frame rate at the title screen | 29 fps |
| Resident memory in a world | about 1.4 GB |

## Not yet deterministic

Two screenshots of the same scene differ in almost every pixel, even with `/tick freeze`:

- clouds move on the client's own clock, not the game tick;
- chat lines fade out, and command feedback appears in the frame;
- the held item and hand are drawn.

Reference images need clouds off, the HUD hidden, chat cleared and a fixed camera before frames can be
compared. That is the next step for render nodes, together with a frame request in the agent interface
instead of the probe.
