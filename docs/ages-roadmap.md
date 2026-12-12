# Imperfect Materials — Ages & Materials Science Roadmap

*Imperfect Materials* is a Minecraft tech mod built to **teach real Materials Science** through playable engineering:
- **SevTech: Ages-style eras** — each Age is a distinct technological paradigm; electricity is strictly its own later Age, and vanilla early-game shortcuts (mining iron in 2 minutes, smelting metals in a cobblestone furnace) are gated so every material earns its place.
- **Extreme Reactors-style machines** — no tedious Create-style shaft/gearbox/belt contraptions, and no opaque single-recipe grey boxes. Machines use **plug-and-play color-coded ports** (blue = fluid, amber = electrical, iron/bronze collar = mechanical), are built from **real engineering anatomy** (linings, crucibles, electrodes, insulators), and expose **clean, informative Controller GUIs** alongside legible world visuals.
- **Breakage & Failure as a core primitive** — every failure is legible in-world, local and recoverable (reclaim/remelt metal, splice cables, replace cracked linings), and points directly to a Materials Science fix.

---

## 1. The 4 Parallel Material Tracks × 5 Ages

Materials advance along **4 parallel tracks** that cross-pollinate at clear gateways (visualized in-game via per-Age Advancement tabs):

| Age | Power & Paradigm | Metals | Ceramics & Refractories | Organics & Polymers | Chemistry & Minerals |
|---|---|---|---|---|---|
| **Age 0 — Primitive** *(clear, low grind)* | Hand + Open Fire | Native Copper, Malachite (soft copper) | Raw Clay → **Earthenware** (pots, molds) | Wood, Hide, **Bone** (early tools, awls) | Charcoal, Limestone |
| **Age 1 — Alloy & Craft** *(first big milestone)* | Hand + Bellows + **Crucible** | Chalcopyrite, Cassiterite (Tin), Sphalerite (Zinc) → **Bronze & Brass** | **Clay Crucibles** & Kiln bricks | **Natural Latex** → **Vulcanized Rubber** *(cured with Sulfur)* | **Sulfur** *(from roasting sulfides)*, **Bone Ash** *(flux)* |
| **Age 2 — Mechanical & Ferrous** *(industrial scale begins)* | **Waterwheel** *(purely mechanical — no electricity)* | **Cast Iron**, **Wrought Iron**, **Steel** *(carbon control + quench/temper)* | **Firebrick / Refractory** *(survives iron heat)* | Reinforced rubber belts, **gaskets** (seals & pumps) | Fluxes, lime, slag management |
| **Age 3 — Electrical & Synthetic** | **Dynamo** + Insulated Circuits (NeoForge FE) | **Electrolytic Copper (99.9%+)**, **Aluminum** *(electrolysis)* | **Porcelain** *(kaolin + bone ash → high-voltage insulators)* | **Synthetic Polymers** *(Bakelite / phenolic housings)* | Acids, electrolytes, chemical reagents |
| **Age 4 — Precision & Fab** | Regulated Electric + Cleanroom | **Ultra-pure Silicon** *(zone refining)*, **Wafers** | Technical ceramics (crucibles, wafer boats) | Thermoplastics & photoresists | Dopants, etchants |

### Key Cross-Track Gateways ("Why do I need this?")
- **Bone (Organics) → Ceramics & Refining:** Bone provides Age 0 tools and **Bone Ash** flux for Porcelain & assaying.
- **Roasting Sulfides (Metals) → Sulfur (Chemistry) → Vulcanized Rubber (Polymers):** Roasting Chalcopyrite/Sphalerite yields Sulfur, which cross-links Raw Latex into tough Cured Rubber.
- **Clay Crucibles (Ceramics) → Alloys (Metals):** Bronze and Brass are never 3×3 crafting-table recipes — they are melted and proportioned in a Crucible.
- **Firebrick (Ceramics) → Ferrous Metallurgy (Metals):** Clay linings crack at iron temperatures; Firebrick unlocks Iron & Steel.
- **Porcelain (Ceramics) + Vulcanized Rubber (Polymers) → Electricity (Age 3):** Porcelain insulators and rubber cable jackets are required for safe electrical circuits and electrorefining tanks.

---

## 2. Rethinking Vanilla Early Game
- **Vanilla Furnace:** Limited to cooking food, charcoal, and low-temperature drying/baking — it cannot smelt metal ores.
- **Ore Gating:** Vanilla Stone tools cannot mine Iron Ore; **Bronze** (Age 1 milestone) unlocks deeper ores, and Iron reduction requires Age 2 Refractory temperatures.
- **Pacing:** Age 0–1 is fast, intuitive, and low-grind so the player immediately experiences *Prospect → Process → Fail → Fix → Succeed*. Satisfying industrial scale and automation grind kick in from Age 2 onward.

---

## 3. Machine Design Standard (Progressive Instrumentation + Extreme Reactors Pattern)

**The UI itself is part of the tech tree:**
- **Age 0–1 (Primitive — In-world, no digital GUI):** Primitive hearths, clay kilns, and taps have no control panels — you interact directly in-world and judge state by **eye, ear, and touch** (glow color, smoke/fumes, sound, cup fill level).
- **Age 2 (Mechanical & Ferrous — Analog gauges & basic interfaces):** Mechanical dampers, simple pyrometer/temperature dials, and basic crucible/furnace screens unlock as you build real instruments.
- **Age 3–4 (Electrical & Precision — Full Controller GUIs & telemetry):** Full Extreme Reactors-style Controller GUIs with exact `% purity`, live `FE/t`, current/voltage, carbon %, automated thermostats, and wafer yield maps.

1. **Real engineering anatomy:** Players build/assemble meaningful parts (linings, crucibles, anodes/cathodes, insulators, coolant/electrolyte) where material choice directly changes temperature limits, efficiency, purity, and failure modes.
2. **Earned measurement & control:** Better materials unlock better measurement instruments and tighter control loops rather than giving endgame readouts for free in Age 0.
3. **Standardized, color-coded ports:**
   - **Blue port:** Fluid intake / discharge (water, electrolyte, coolant).
   - **Amber/Copper port:** Electrical power (NeoForge `Capabilities.Energy.BLOCK`, FE / FE/t).
   - **Iron/Bronze collar:** Mechanical shaft coupling (Waterwheel).
4. **No single-purpose machine bloat:** Unify overlapping early boxes (e.g., one **Kiln / Alloy Furnace** with Oxidizing/Reducing atmosphere instead of separate Roasting Oven + Bloomery).

### Purity & Grading Model
- **Exact `% purity`** lives on in-process batches (blooms, molten crucible charges, electrorefining baths, silicon rods/wafers) so blending and refining math is physically honest and never rounds upward.
- **Stackable tiers** live on finished ingots (keeping chests clean) while only grading metals where a downstream process actually tests that property (e.g., Copper conductivity in cables/wire; Bronze/Brass/Steel differentiated by alloy composition and heat treatment).

---

## 4. Breakage & Failure Primitive & Quantitative Fun Checks

Every core system must define at least one **legible, local, recoverable failure**:
- **Thermal overload (Copper Cable):** Impure or long runs glow warm → hot (smoke) → burn out (sparks, power cut). Fix: splice, shorten run, or upgrade conductor grade in-place (old copper reclaimed).
- **Lining failure (Kiln / Furnace):** Pushing Clay lining into Iron temperatures cracks the lining. Fix: upgrade to Firebrick.
- **Unsealed fluid pressure (Water Pump):** Leaks visibly at the flange until fitted with a shaped Rubber Gasket.
- **Mechanical/Metallurgical failure:** Cold-striking a bloom cracks it; un-tempered quenched steel is brittle; sulfur-rich copper cracks when drawn into wire.

### Quantitative Verification
- **Contrast ratio:** Careful material/process routes must measurably outperform sloppy routes on demanding jobs (≥2× rating/survival gap) while sloppy routes still work on simple jobs.
- **Fast feedback:** Failures should trigger visibly within **2–10 seconds** of an overload or mistake.
- **High recovery:** Reclaiming/remelting off-spec batches or upgrading parts in-place preserves **80–100%** of metal mass.
- **Automated Lab coverage:** Every new system ships with pure `sim/` unit tests, `:lab-assets:check` (1:1 UV density + zero Z-fighting `coplanar-faces`), `labRun` scenarios + vanilla probes, and `labClientRefs`.

---

## 5. Immediate Consolidation Plan (Next Refactor)
1. **Unify `Roasting Oven` + `Bloomery`** into a single **Workshop Kiln / Furnace** with `Oxidizing` (roast → yields Sulfur) and `Reducing` (smelt / crucible alloy) atmosphere modes + a clean Controller GUI.
2. **Add `Sulfur` + `Crucible` Alloying:** Remove placeholder 3×3 crafting-table Bronze/Brass recipes; make Crucible Bronze/Brass the signature Age 1 milestone, and require Sulfur + Raw Latex to produce Cured Rubber.
3. **Add Age 0–1 vanilla gating & Advancements:** Gate vanilla furnace metal smelting & iron ore behind Age 1 Bronze, and expose the 4 Material Tracks via clean Advancement tabs.
4. **Keep Age 2 (Waterwheel/Pump/Ferrous) & Age 3 (Dynamo/Cable/Lamp/Electrorefining Tank)** cleanly separated behind their respective Age gateways.
