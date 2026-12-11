# Imperfect Materials

NeoForge mod for Minecraft Java 26.3. The Imperfect Materials creative tab contains five grades of copper ingot, three copper minerals, roasted copper dust, copper bloom, and the Copper Assay Block. Its registry ID is `impmat:assay_block`; worlds that saved it under the old ID `impmat:example_block` load it unchanged. Place it and right-click with an empty hand to hear its copper tap.

See the [design notes](docs/design.md) for the gameplay loop, purity model, and material progression.

## Run locally

Use JDK 25 and the checked-in Gradle wrapper.

```sh
./gradlew build
./gradlew runClient
```

The mod JAR is in `build/libs`. In the dev client, create a Creative world with commands enabled and use `/give @s impmat:assay_block` or open the Imperfect Materials tab.

## Run a lab scenario

```sh
./gradlew labRun
./gradlew labRun -Pscenario=bloomery_malachite
```

Scenarios live in `lab/scenarios/`. Use [assay_and_chest.json](lab/scenarios/assay_and_chest.json) as a starting point for block placement, survival interactions, and recorded-effect assertions. The [bloomery scenario](lab/scenarios/bloomery_malachite.json) shows a timed wait and an in-progress save/reload comparison.

Every scenario checks item counts and whether observed block entities preserve their saved data. Declare expected item consumption and production in `transforms`; for machines with custom saved item slots, name those slots in `item_fields`.

Each run writes `summary.md` and a [v2 timeline](lab/schema/timeline-v2.schema.json) to `build/lab/runs/<scenario>/`. If a scenario has a checked-in summary under `lab/references/`, the run compares against it. Use `-Plab.update=true` to write a reference after reviewing an intentional behavior change.

See the [persistent lab engine guide](docs/lab/engine.md) for running scenarios on a warm server and controlling it through the CLI or MCP.

## Find rich ore pockets

Copper, iron, and gold ore appear with a broad mineral vein in rich pockets. This also applies to their deepslate forms. Mine copper to get mineral samples alongside the usual raw copper. Rich copper gives two samples instead of one. Rich iron and gold each give one extra raw metal.

Zinc and tin generate in newly explored Overworld chunks. Zinc generates between Y 0 and 48, and tin between Y 24 and 96, where the rock can host ore. Use a stone pickaxe or better. Smelt or blast the raw metal. JEI shows the provisional brass and bronze recipes, which use copper plus zinc or tin, respectively.

## Run the copper machines

The machines are in the Imperfect Materials creative tab and have shaped crafting recipes. JEI is installed in the Gradle dev client. Search by machine name, press **R** to see how to craft it, and open the information tab for the processing steps.

- **Bloomery** — place it with a free block above the base. Load malachite, native copper, chalcopyrite, or roasted copper dust, then add charcoal. Right-click the bloom at the hearth when the smoke stops. Sneak-right-click the base with an empty hand while firing to work the bellows.
- **Trip Hammer** — place it with a free block behind the crank. Light a campfire beside or below the anvil and right-click the anvil with a copper bloom. Once the bloom glows, right-click the copper crank four times, then take the ingot from the anvil. The bloom stays hot while the fire supplies heat. Cold strikes can crack it and lower the finished ingot’s grade.
- **Roasting Oven** — an optional step for chalcopyrite. Add chalcopyrite and coal or charcoal, then collect the dust from the tray. Direct firing in the bloomery reduces purity by 15 percentage points in the game.

Right-click a furnace to check progress. Sneak-right-click with an empty hand to unload a charge before firing or retrieve a bloom from the anvil. Blooms carry their measured purity. Letter grades describe the finished ingot.

To see chemical names and formulas on raw minerals, enable **Show mineral compounds** in the Imperfect Materials config screen.

## Inspect assets in the real client

[MC Mods Dev Bridge](https://github.com/7starsseeker/MCModsDevBridge) provides the loopback probe used here. Its standalone NeoForge probe can run on macOS through ModDevGradle. The upstream PowerShell orchestrator targets Windows. [devbridge](https://github.com/Flatts3000/devbridge) has a similar screenshot and command workflow and targets Minecraft 26.1.2 at the time of this port. [Screenplay](https://adam-k-ali.github.io/DWM/) is prior art for scripted client scenarios and CI screenshots.

Build the optional probe in a separate checkout with JDK 25. This is the revision tested with this project.

```sh
git clone https://github.com/7starsseeker/MCModsDevBridge.git
git -C MCModsDevBridge checkout 565cc1f65d78af2c7842aac0769df3ce01f31366
(cd MCModsDevBridge/lab/neoforge && bash ./gradlew -Pneo_version=26.3.0.103 build)
```

Copy `MCModsDevBridge/lab/neoforge/build/libs/mcdev_probe-1.0.3.jar` into this project's `run/asset-client/mods/`, then run `./gradlew runAssetClient`. The probe is only loaded from that run directory and is outside the mod's Gradle dependencies. Disable pause on focus loss with **F3+P** once in a world, or set `pauseOnLostFocus:false` in `run/asset-client/options.txt` while the client is closed. Enable **Show Subtitles** to see when the test sound plays. Set `tutorialStep:none` in that same options file to clear the movement tutorial from screenshots.

In another terminal, use Python 3.10 or newer. The stage command opens a dedicated Creative flat world from the title screen, sets up the assay block between vanilla copper references and loads the five grades into the hotbar.

```sh
python3 tools/asset_client.py stage
python3 tools/asset_client.py action move '{"mode":"walk","look":{"yaw":0,"pitch":17},"durationMs":350}'
python3 tools/asset_client.py command 'tp @s 0.5 81 -2.8 0 17'
python3 tools/asset_client.py shot assay.png
```

Use walking for approach and collision checks. Use `tp` with yaw and pitch to reproduce a camera angle, and use screenshots from several angles for model and texture checks. The probe also supports inventory inspection and block interactions. It defaults to port 39837 for this project. For another port, pass `-PassetPort=PORT` to Gradle and `--port PORT` before the Python subcommand. Both commands read the optional `IMPMAT_PROBE_TOKEN` environment variable.

## Make and iterate on assets

- **Pixel textures** live in `src/main/resources/assets/impmat/textures`. The assay block uses 16×16 PNGs drawn programmatically. I can change the palette and individual pixels and compare the result next to vanilla copper. Use nearest-neighbor scaling for enlarged previews.
- **Block geometry** lives in `models/block/assay_block.json` under the same asset directory. Four cuboids define the base, body, rim, and inset. I can edit their coordinates and per-face UVs directly, or open the JSON in [Blockbench's Java Block/Item format](https://blockbench.net/wiki/blockbench/formats/) for visual editing. Reassign the PNGs in Blockbench if texture paths do not resolve on import. Java code in `AssayBlock` supplies the matching outline and collision shape. Update both when changing the silhouette. At vanilla 16×16 density, map one texture pixel per model unit on each axis. A 14×3 face uses a 14×3 UV rectangle. Paint thin faces as strips and check new models with a square grid texture, then inspect a close, straight-on view in Minecraft beside a vanilla block.
- **Sounds** are positional mono Ogg Vorbis files under `sounds/`. The assay tap was synthesized from decaying sine waves and a short noise transient, then encoded with FFmpeg. The sound event is linked in `sounds.json`. Compare it in game from nearby and farther away, and use subtitles to confirm the event fired. [NeoForge sound docs](https://docs.neoforged.net/docs/resources/client/sounds/)
- **Reloading** for packaged resource edits starts with `./gradlew processResources` and **F3+T** in the dev client. A resource pack in the dev run's `resourcepacks` directory can also override assets for quick visual comparisons. Restart the client after Java changes such as new registrations, collision shapes, or sound triggers. [Minecraft debug shortcuts](https://help.minecraft.net/hc/en-us/articles/360059148111-Hotkeys-in-Minecraft-Java-Edition)
