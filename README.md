<p align="center">
  <img src="docs/assets/impmat_icon.gif" alt="Imperfect Materials" width="128" height="128" />
</p>

<h1 align="center">Imperfect Materials</h1>

<p align="center">
  <img src="https://img.shields.io/badge/Minecraft-26.1.2-2c6e49?style=flat-square" alt="Minecraft 26.1.2" />
  <img src="https://img.shields.io/badge/NeoForge-26.1.2.128-a85b3a?style=flat-square" alt="NeoForge 26.1.2.128" />
  <img src="https://img.shields.io/badge/Java-25-2b74a3?style=flat-square" alt="Java 25" />
</p>

<p align="center">
  No two materials are the same, and no two breakages are the same.
</p>

---

Imperfect Materials replaces generic smelting and interchangeable metals with real physical behavior. Purity matters, sulfur ruins copper if you skip roasting, zinc boils out of an unsealed crucible at 907 °C, clay linings crack under thermal shock, and every material carries visible traits you can read on its tooltip and trace through an in-game dependency tree.

## What's in the mod

### Quality tiers & material traits
Every metal and alloy ingot (`Copper`, `Tin`, `Zinc`, `Lead`, `Silver`, `Bronze`, `Brass`) is graded across five tiers with distinct textures, a 5-pip quality bar, and Roman numeral Shift badges (`I`–`V`):

- **Crude (`I`)** — under 60% purity (default for vanilla furnace smelting)
- **Impure (`II`)** — 60–85%
- **Standard (`III`)** — 85–95%
- **Refined (`IV`)** — 95–99.9%
- **Electrolytic (`V`)** — 99.9%+

Items display physical traits as pixel-art tooltip pills (`Ductile`, `Conductive`, `Low-Melting`, `Volatile`, `Hardened`, `Corrosion-Proof`, `Elastic`, `Insulating`, `Piezoelectric`, `Shear-Thickening`, `Dense`, `Low-Melt Alloy`, `Corrosive`, `Flammable`).

### Worldgen & exploration
Ores and reserves follow geological depth zones in the Overworld:

- **Shallow stone:** Malachite, Tin (`Y 24..96`), Kaolin Clay (`Y 48..112`), Limestone (`Y 16..72`), and Rubber Trees in jungles and swamps.
- **Hydrothermal & deep deepslate:** Zinc (`Y -32..32`), Galena (`Y -48..16`), Oil Shale Reserves (`Y -16..68`), Volcanic Sulfur Vents (`Y -48..20`), and deeper Chalcopyrite.
- **Chest loot:** Abandoned Mineshafts, Village Blacksmiths, Jungle Temples, Desert Pyramids, and Shipwrecks contain early minerals, crucibles, pyrometers, latex taps, crystal seeds, and raw bitumen.

### Machines, chemistry & logistics
- **Roasting Oven & Bloomery:** Roast Chalcopyrite to drive off sulfur (recovering `Sulfur` as a byproduct) before reducing copper blooms with charcoal and manual bellows.
- **Trip Hammer & Waterwheel:** Forge hot blooms over a recessed campfire manually or with a flowing-water Waterwheel. Cold strikes crack the bloom and drop its grade.
- **Alloy Crucible:** Melt **Bronze** (`3 Cu + 1 Sn`), cement **Brass** (`3 Cu + 1 Zn` — sneak-click to seal the cast-iron lid or the Zinc vaporizes at 907 °C), make **Tin-Lead Eutectic Solder** (`183 °C`), cupel **Refined Silver** from Galena with **Bone Ash**, and vulcanize **Raw Latex + Sulfur** into **Cured Rubber**. Upgrade the 1150 °C clay lining in place with **Refractory Firebrick** (`1600 °C`).
- **Gases & Acids:** Bottle **SO₂** from sulfur or natural **Volcanic Sulfur Vents**, bubble it through a filled **Workshop Quench Trough** to make **Sulfuric Acid (`H₂SO₄`)**, react Zinc + Acid to bottle **Hydrogen (`H₂`)**, and ignite Hydrogen on a crucible for a `+400 °C` oxy-hydrogen flare.
- **Crystals & Non-Newtonian Polymers:** Grow **Piezoelectric Quartz Crystals** that convert footsteps or adjacent Trip Hammer strikes into cyan sparks, chimes, and 15-strength Redstone pulses. Craft **Dilatant Impact Pads** that lock rigid on impact to absorb 100% of fall damage.
- **Tanks, Pipes & Power:** Store 16,000 mB in stackable glass-walled **Workshop Fluid Tanks** (standard NeoForge Fluid capability), move water with 6-way **Brass Fluid Pipes**, pressurize up to 64 gas bottles in **Pressurized Gas Cylinders**, store reagents in **Glazed Ceramic Storage Jars**, and generate 120 FE/t with a Waterwheel-driven **Dynamo** over quality-limited **Insulated Copper Cable**.
- **In-game Guidance:** Right-click the **Materials Science Field Manual** to open a pannable, zoomable orthogonal dependency tree (hover any item to light up its full upstream and downstream paths). In dev, JEI, Jade, and Oracle Index (`H` key) are preloaded.

## Run locally

Requires **JDK 25**.

```sh
./gradlew build
./gradlew runClient
```

The built mod JAR is written to `build/libs/` and has zero required runtime dependencies.

## Verification & Lab

The project includes a pure simulation test suite, an asset linter (`:lab-assets:check`), a dedicated-server bytecode check (`labClientRefs`), a GameTest scenario runner (`labRun`), a randomized fuzzer (`labFuzzQuick`), and a dedicated server smoke test (`labServerSmoke`).

```sh
./gradlew build labRun labFuzzQuick labClientRefs labServerSmoke
./gradlew labRun -Pscenario=alloy_crucible_metallurgy
```

- Scenarios live in `lab/scenarios/` and automatically run with six vanilla probes (`break`, `chunk_reload`, `explosion`, `hopper_in`, `hopper_out`, `piston`).
- See [docs/ages-roadmap.md](docs/ages-roadmap.md) for the progression plan and [docs/lab/engine.md](docs/lab/engine.md) for the Lab harness.
