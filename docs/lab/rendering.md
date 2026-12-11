# Lab frame capture

Lab frames are 854 × 480 PNGs from the real Minecraft 26.3 client. The render client connects to a selected Lab engine as a temporary spectator and uses SDL's offscreen driver, Vulkan and OpenAL's no-output device. It does not need the optional MCDev asset probe.

## Capture or compare a frame

Use a disposable Lab engine, or a dedicated development engine bound to `127.0.0.1` with `online-mode=false`. Prepare the scene, freeze the engine and read `game_time` from its status. Pass that exact tick and the camera to `lab_frame` in the Lab MCP server:

```json
{
  "tick": 1234,
  "camera": {
    "x": 1.5, "y": -48.5, "z": -3.5, "yaw": 0, "pitch": 20,
    "dimension": "minecraft:overworld"
  },
  "reference": "path/to/reference.png"
}
```

The CLI also accepts `frame TICK CAMERA_JSON [--reference PNG]`. Use the same engine selection as for `status` and `freeze`. The camera uses absolute eye coordinates, Minecraft yaw and pitch in degrees, and defaults to the overworld. A tick is the engine's `game_time`, independent of the scenario's own tick count. The request holds the existing frozen tick while the client runs. It fails if the selected tick is not the current frozen tick. To choose a future tick, step or sprint the engine before requesting a frame.

The result gives the artifact `path`, frame dimensions, SHA-256, actual tick and camera. Supply `reference` to compare decoded pixels (including alpha). `comparison.equal` is true on an exact match, and `comparison.changed_pixels` counts differing pixels when dimensions match. A frame without a reference can become the reference for a later request. Request directories and logs are under `build/lab/frames/`.

Clouds and screen effects are off; HUD, chat, toasts, subtitles and the spectator's hands are hidden. The camera is fixed without motion interpolation, atlas animation starts in a fixed phase, and chunk fades are off. Capture waits for the requested pose and its terrain, then checks that consecutive GPU readbacks match. Compare captures from the same scene, resource set and renderer. Shader, driver and texture-filtering differences can change pixels across machines, and client-side effects provided by other mods can still change a scene.

## Smoke test

On a Mac with Vulkan support:

```sh
python3 tools/lab-engine/render_smoke.py --accept-eula
```

To also verify the captured tick-60 `assay_and_chest` frame against a saved baseline PNG pixel-for-pixel (`comparison.equal` true and `comparison.changed_pixels` equal to `0`), pass `--reference`:

```sh
python3 tools/lab-engine/render_smoke.py --accept-eula --reference lab/references/assay_and_chest.png
```

For Linux CI with Docker:

```sh
sh tools/lab-engine/render-container.sh --accept-eula
```

Pass `--accept-eula` only if you accept the [Minecraft EULA](https://www.minecraft.net/eula). Both commands stage `assay_and_chest` in a fresh loopback engine, capture two independent frames at the same camera and tick, and check that changing the camera changes the pixels. The container selects Mesa lavapipe explicitly, checks that Vulkan sees a software device, and mounts neither a display server nor a GPU device. The Linux runner writes images and logs to `build/lab/render-container/`.

## Reference baselines and CI

Checked-in baselines for the tick-60 `assay_and_chest` smoke frame are stored per renderer because driver, shader and texture-filtering differences can change pixels across GPUs:

- `lab/references/assay_and_chest.png` — macOS Vulkan baseline.
- `lab/references/assay_and_chest.lavapipe.png` — Linux Mesa lavapipe software-renderer baseline.

The `render-smoke` job in `.github/workflows/build.yml` runs on `ubuntu-latest` after `build`. It installs `libegl1`, `libfontconfig1`, `libgl1`, `libvulkan1`, `mesa-vulkan-drivers` and `vulkan-tools`, selects `/usr/share/vulkan/icd.d/lvp_icd*.json` via `VK_DRIVER_FILES`, confirms `PHYSICAL_DEVICE_TYPE_CPU` in `vulkaninfo --summary`, and runs:

```sh
python3 tools/lab-engine/render_smoke.py --accept-eula --reference lab/references/assay_and_chest.lavapipe.png
```

On failure, the job uploads `build/lab/frames/` (including captured PNGs, client/engine logs and `vulkaninfo.txt`) as the `render-smoke-frames` workflow artifact.
