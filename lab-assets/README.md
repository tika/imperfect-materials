# lab-assets

Static checks and text views of the mod's assets that don't need the game. This is a plain Java 25 project with JUnit 5 and Gson. It reads `../src/main/resources`, `../src/generated/resources` and `../src/main/java/me/swpie/impat/ImperfectMaterials.java` in place.

## Asset checks

```sh
./gradlew :lab-assets:test
```

| Check | What it verifies |
|---|---|
| `json-valid` | Every `.json` and `.mcmeta` under `assets/` and `data/` parses as strict JSON. |
| `blockstate-model` | Every variant and multipart `model` in a blockstate names an existing model. |
| `item-definition-model` | Every model in `assets/impmat/items/*.json` (26.x item model definitions) exists. |
| `model-parent` | Every model's parent chain reaches existing models. |
| `model-texture` | Literal textures in mod models exist as PNGs. In rendered models, every face `#var` resolves through the parent chain (vanilla parents included) to an existing PNG. Blockstate models also need `#particle`, and generated item models need `layer0`. |
| `uv-density` | Each face with explicit `uv` has a UV rectangle the size of the face in model units (README rule: 1 texel per unit at 16×16). Face rotation 90 or 270 swaps the axes. |
| `registration` | Each registered block has a blockstate, an en_us `block.impmat.<id>` entry and `loot_table/blocks/<id>.json`. Each registered item has `items/<id>.json` naming a model, and non-block items have `item.impmat.<id>`. |
| `sound-file`, `sound-mono` | Each `sounds.json` entry exists as `.ogg` with a Vorbis identification header. Positional sounds are mono: every event except `music.*`, `ui.*` and `"stream": true` entries. |
| `sound-registered`, `sound-subtitle` | Registered sound events are in `sounds.json`, and their subtitle keys are in en_us. |
| `texture-png`, `texture-size`, `texture-animation` | Each texture has a PNG signature and decodes. Width and height are multiples of 16. Vertical strips (height = n × width) have a `.mcmeta`. |

Known failures go in `allowlist.txt` as `<check> <subject> -- <reason>`. The failing test prints the subject. An entry that no longer matches a finding fails `allowlistHasNoStaleEntries`.

**Vanilla references.** `minecraft:` models and textures are checked against a jar that contains `assets/minecraft/…`. The tools find it in this order:

1. `-PvanillaJar=…`, `-Dimpmat.vanillaJar=…` or `IMPMAT_VANILLA_JAR`.
2. `../build/moddev/artifacts/minecraft-patched-<version>.jar`, which ModDevGradle writes during the root build.

Without a jar, these references are printed as "unverified" and don't fail the checks. Vanilla `.ogg` files are in the launcher's asset index, not the jar, so `minecraft:` sounds are never verified.

**Registration parser limits.** `Registrations` uses regular expressions on `ImperfectMaterials.java`. It recognises:

- `BLOCKS` / `ITEMS` / `SOUNDS` `.register*("literal", …)` calls
- `ITEMS.registerSimpleBlockItem(FIELD)` and `ITEMS.registerSimpleBlockItem("id", FIELD)`
- one-`String` helpers such as `registerOre("zinc_ore")` or `machineSound("x")`, which return `BLOCKS` / `ITEMS` / `SOUNDS.register…(["prefix" +] param, …)`

It misses ids that come from constants or loops and registrations in other files. In the manifest, a missed registration shows up as an `unregistered-asset` gap.

## Texture as text

```sh
./gradlew :lab-assets:texture -Pfile=impmat:item/copper_ingot_a
./gradlew :lab-assets:texture -Pfile=impmat:item/copper_ingot_a -Pcompare=minecraft:item/copper_ingot
java lab-assets/src/main/java/me/swpie/impat/lab/TextureText.java src/main/resources/assets/impmat/textures/block/tin_ore.png
```

The plain `java` form is a single-file source launch that needs JDK 21 or newer and no build. A texture argument is one of:

- a PNG path, relative to the repository root
- a texture id: `impmat:block/tin_ore`, or `minecraft:block/copper_ore` from the vanilla jar
- `<jar>!/<entry>`

To list vanilla textures, run `unzip -l build/moddev/artifacts/minecraft-patched-*.jar 'assets/minecraft/textures/block/*'`.

The output has these parts:

- the size, and the frame count for animation strips
- a palette key with hex, alpha, OKLCH lightness (0–100), chroma, hue and pixel count, darkest first
- a character grid with `.` for transparent pixels
- lightness, chroma and hue statistics with histograms

`--compare` prints both textures side by side, plus the difference in mean lightness, chroma and hue. If a texture has more than 62 colours, the closest colours are merged into one key, and the palette says how many were merged.

## Content manifest

```sh
./gradlew :lab-assets:manifest
```

This writes `lab-assets/build/lab/content.json` and `content.md`. For every registered block and item, they list:

- the blockstate or item definition
- models and resolved textures
- the lang key and name
- the loot table and its drops
- recipes that produce or use it, directly or via a tag
- block and item tags, including nested ones

The `gaps` list has three severities:

- `error`: a check finding that isn't allow-listed
- `allow-listed`: a check finding with its allow-list reason
- `info`: `unreferenced-model`, `unreferenced-texture`, `unregistered-asset`, and `no-data-source` (no recipe or loot table produces the item, so it may come from Java code)

`unverified` lists the references that couldn't be checked.
