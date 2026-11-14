# Workshop and progression

The core loop is **read the material, make a process choice, then verify the result**. Start with clay, charcoal, and tools the player can operate by hand. Later machines should give the player a way to reproduce a successful batch and increase throughput. Keep one cheap route to a usable product so experimenting with quality feels optional until the player chooses a job that demands it.

See [From ore vein to cleanroom](material-progression.md) for graded ore drops, blending, refining, and the proposed fabrication loop.

## First playable workshop

| Machine | What the player sees and does | Why it belongs |
| --- | --- | --- |
| Bloomery | A rough clay shaft with a recessed fire mouth and a leather bellows. Load ore, add charcoal, and optionally work the bellows. Smoke leaves the shaft while firing. The finished bloom appears in the hearth. | It is the everyday route from ore to a workable bloom. A player attending the furnace can finish faster. A player building elsewhere can leave it to run. |
| Roasting Oven | Pale refractory casing, a recessed cast-iron door, narrow hot vents, and a small copper handle. Roast chalcopyrite before reduction when the expected grade matters. | It saves purity on sulfur-rich feed. Direct firing is cheaper in equipment, fuel, and time. Compare the two outputs before designing a deeper roasting minigame. |
| Trip Hammer | A visible bloom, a cast frame, and an anvil connected to the crank by a timber beam. Place the bloom on the anvil, heat it until it glows, then turn the copper crank four times. | The player manages heat to protect usable quality. The glow persists while the campfire supplies heat. Finishing quality changes the ingot grade. The bloom carries its measured composition. |

The first balance test should send two portions of the same chalcopyrite batch through direct reduction and roasting plus reduction. Finish both at the hammer, then use the resulting grades in a device that makes the difference obvious. If both grades serve the same jobs, give sulfur removal a visible consequence such as reduced cracking in wire drawing before expanding the roasting branch.

### Machine screens and feedback

Keep a normal batch legible from the front of the machine. Use one accent at the working face and coordinate movement, particles, and sound with the actual operation. Draw clay, cast metal, timber, and leather as distinct surfaces. Use consistent edge widths and one texture pixel per model unit on world geometry.

When the player needs a screen, use vanilla-sized slots and an input → process → output layout. Lead with the current state and the immediate reason a batch stopped. Reveal composition, temperature, and settings on hover or in an inspection panel. Sample states are `Needs charcoal`, `Shaft blocked`, and `Ready to collect`. Keep recipes and alternate routes in JEI. A future Jade overlay can expose the same short state at the crosshair.

## Progression after the workshop

| Order | Material and process | Machine or station | Playable choice and payoff |
| --- | --- | --- | --- |
| 1 | Found copper → bloom → copper ingot, plate, rod, or wire | Deposit sampling, existing workshop, drawbench | Mineral form determines preparation. Add a visible sample source and a cheap assay before adding more ores. Draw thinner wire with more passes. Stop early when a thicker conductor is enough, or anneal between passes for demanding work. |
| 2 | Copper wire + charcoal or mechanical power → first lighting circuit | Small generator, lamp, replaceable fuse | Wire length and current matter. Hold the load constant and compare otherwise identical short runs. A weak circuit flickers or trips a fuse under load. A stable circuit lights a workshop reliably. This is the first full survival milestone. |
| 3 | Clay and crushed refractory → kiln ware and crucibles | Kiln, then crucible and casting bench | Thick ware benefits from a gentler heat schedule. Run a faster batch with a risk of thermal shock, or match the firing profile to the ware. Earn vessels that withstand more demanding melt cycles. |
| 4 | Measured copper melts → blended charge → cast plate or wire stock | Heated tank and sampler, then casting bench | Mix by mass to hit a target composition on the readout. Spend clean copper to salvage a borderline batch, or save it for contact material. Control the pour and cooling enough to avoid common casting defects. |
| 5 | Hematite and selected iron ores → wrought iron → steel | Iron hearth, hammer dies, carburizing furnace | Wrought iron unlocks stronger tooling. For steel, carbon content targets a useful band for the intended part. Let the player choose heat treatment to trade toughness for hardness. Test the result with a drill tip or hammer die. |
| 6 | Polymer feedstock → insulation, seals, and housings | Mixer and extruder | Choose insulation for hot cables or flexibility. Mix, extrude, and reuse thermoplastic offcuts. Save permanent cures for parts that benefit from them. |
| 7 | High-purity silicon → wafers → doped components | Crystal growth chamber, slicer, inspection bench | Balance throughput against stability. Inspect where flaws land on a small wafer map, then cut around them or use the wafer for a less demanding sensor. Good wafers unlock process sensors and automated control. |

Start iron after the first simple copper circuit makes grades matter. Introduce ceramics early enough to support melting, then build the tank and automated heat controls once there is a batch worth protecting. Treat semiconductor work and speculative endgame machines as later tiers.

## Rules for prototypes

- **Expose one meaningful variable first.** Give the player a readable outcome before introducing impurity species, detailed heat curves, or wear.
- **A process failure should create a decision.** Reheat a cold bloom, blend a borderline batch, swap insulation, or fix a fuse. Let the player see what happened and recover useful material when it fits the process.
- **Retire repetitive hand work through upgrades.** A manual bellows is a good first interaction. A mechanical drive or regulated draft is a good reward once the player can demonstrate the process.
- **Track the property that actually changed.** Store chemistry, temperature, and condition independently as the simulation grows. Label a gameplay simplification when it compresses several metallurgical steps into one.
- **Test contrast with matched samples.** Use the same feedstock and compare direct versus roasted, cold versus hot, then thin versus thick wire under the same load. Observe the machine, the GUI, and the resulting item.

The short-term target is the first reliable lamp. Test whether a player can explain why the first wire failed and improve it on a second attempt. This gives every upstream machine a reason to exist.
