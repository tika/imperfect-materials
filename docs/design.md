# Imperfect Materials design

Build a factory whose reliability comes from understanding and controlling materials. Start with readily available metals and failure-prone equipment. Progress through stabilization, refinement, and optimization toward control over the material itself. The recurring challenge is tuning a process and keeping it stable. The payoffs are a rare high-purity find, the first stable automated feedback loop, and a machine upgrade you can see and hear.

## Purity and condition

These are the proposed gameplay grades for stackable finished goods. Exact measurements remain useful for batches and precision work.

| Grade | Name | Proposed purity |
| --- | --- | --- |
| D | Dirty | 0% to below 60% |
| C | Standard | 60% to below 85% |
| B | Refined | 85% to below 95% |
| A | High-Spec | 95% to below 99.9% |
| S | Perfect | 99.9% and above |

The trip hammer uses these ranges to calculate a baseline for the finished ingot. A sample at a shared boundary takes the higher grade, and A extends up to the S threshold. The 99.9% threshold for S and 99.9999% for the endgame power lines are separate targets.

- Show the exact grade in the hover tooltip and in the bottom-left of item slots while Shift is held in a GUI. Use familiar silhouettes and subtle material cues such as a clean bevel, oxide film, pitting, or entrained slag. Reserve distinct silhouettes for distinct forms such as ore clusters, blooms, wire, and plates.
- Surface condition and bulk chemistry are different measurements. The first sprites use casting finish as a gameplay cue. Future process simulation can track finish and defects independently of grade. Patina can form on pure copper. The color of a surface cannot tell a player whether the bulk is 99% or 99.9% copper.
- Put exact batch composition in the world-placed silo and liquid tanks. Preserve values such as 91.2% through storage. When compatible batches mix, compute the mass-weighted composition so the amounts of copper and each impurity are conserved. This lets players rescue a bad batch by blending it with a cleaner one.
- The crucible and tank display temperature, exact purity and measured impurities. Example display from the notes is `Molten Copper: 1400°C | Purity: 91.4% (Sulfur: 5%, Iron: 3%)`. Any remainder needs accounting if the UI presents a complete composition.
- Silicon wafers, turbine blades, and laser focusing lenses are unique precision parts. A specialized case can carry five wafers, each with its own persistent defect map.

## Materials

| Family | Roles | Processing or failure |
| --- | --- | --- |
| Metals | Conductors, heat transfer, structural frames | Oxidation, fatigue cracks, work hardening |
| Polymers | Wire insulation, fluid seals, casings | Extrude thermoplastics for reuse, use thermosets for permanent heat-resistant casings, use elastic materials for flexible parts |
| Ceramics | Furnace linings and high-temperature crucibles | Thermal shock from rapid heating |
| Semiconductors | Computing, sensors, solar | Doping errors affect conductivity |

## Copper wire vertical slice

1. Obtain dirty copper feedstock with variable measured composition.
2. Heat it in a coal-fired crucible. Hold it in range and show `OXIDIZING` when it overheats.
3. Draw molten copper through the spooler into graded wire.
4. Connect a generator and lightbulb. Show low-grade wire heating and the bulb flickering. A better wire or a better operating point gives the player a visible improvement.

The first powered furnace and its overheated wire establish the starting problem. A crystal growth chamber later rewards temperature stability, manual tuning, or Redstone feedback control. Silent machines and low heat loss make improvements visible in the factory. The Quantum Anvil or Zero-Point Fabricator is an endgame idea for atomic-scale transmutation. The notes propose six-nines power lines, a catastrophic failure on bad feed, and a near-silent factory with a blue glow as visual fiction.

## Ore and machine progression

[The original ore and machine notes](materials-and-machines-notes.md) cover Malachite, Chalcopyrite, Native Copper, Hematite, Magnetite, Bog Iron, Global Loot Modifiers, and a parallel progression through the Roasting Oven, Bloomery, and Trip Hammer to the Thermal Excavator. Keep this progression in view alongside the copper wire slice. The two notes propose different MVP endpoints. The copper wire loop is the first implementation target and the excavator is a separate milestone.

The three copper clusters, roasted copper dust, and copper bloom are available in the creative tab. Copper Bloom stores its measured purity fraction. The creative tab includes a 91.2% sample. The completed roast models sulfur as removed. Technical tooltips are optional and show the real-world compound and formula of each raw copper mineral.

Use the supplied malachite image as a reference for irregular teal-green mineral crust on brown host rock. Malachite is a basic copper carbonate and an ore mineral. Chalcopyrite is copper iron sulfide. Check the chemistry of each step before treating the draft penalties, byproducts, depth ranges, or glow effects as real metallurgy. Keep actual composition, yield, and casting defects separately observable as the simulation grows.

### Copper visual language

Use the existing Minecraft ingot silhouette for finished copper and use shape to distinguish the ore, dust, and bloom. Carry warm copper-red through exposed metal and hot process material. Use teal for malachite and weathered copper fittings, and keep chalcopyrite brass-yellow. The bloomery is a two-block earthen shaft with a smoke-blackened mouth. Keep copper to small fittings. The one-block-high trip hammer spans two blocks with a stone base, timber lever, and steel head.

The first copper loop is ore → bloomery → trip hammer. Players may fire chalcopyrite directly for a quick batch or roast it first to avoid a 15-percentage-point game penalty. Roasting earns its place when it changes the result, while malachite and native copper go straight to the bloomery. The current penalty is a balance value. Real roasting, matte formation, and smelting involve distinct reactions, yields, and sulfur-bearing off-gas.

The trip hammer turns a visible bloom into an ingot in four crank strikes. A lit campfire beside or below the anvil heats the bloom until it glows and keeps it hot. The bloom cools when the heat source goes out. Hot strikes contribute positively to the finished grade and cold strikes contribute negatively. The sign of the total changes the output by up to one grade. This models usable finishing quality rather than a change in chemical composition. Nominal bloom purities for unmeasured malachite, native copper, and roasted dust are 55%, 98%, and 88%.

See the [workshop roadmap](workshop-roadmap.md) for the first survival milestone and the planned materials and processes.

See the [mod design references](mod-design-references.md) for machine faces, in-world feedback, and GUI conventions.

## Mod compatibility

Keep ordinary Minecraft materials visually familiar. Graded copper keeps its own item ID and can participate in recipes that use the shared `c:ingots/copper` tag. A recipe that explicitly asks for `minecraft:copper_ingot` needs a dedicated integration. Grade-sensitive machines should read the grade component explicitly. Define how ungraded input maps to a grade at each machine boundary before implementing generic imports. Treat an ore-drop replacement as a compatibility decision and preserve access to normal raw copper when introducing variants.

## References

- [USGS copper mineralogy](https://pubs.usgs.gov/sir/2017/5118/elements/Copper/Cu_txt.html)
- [USGS malachite reference](https://pubs.usgs.gov/of/2003/ofr-03-395/DESCRIPT/M/malachite_hs254.html)
- [Copper Development Association on surface finishes](https://archive.copper.org/applications/architecture/finishes.php)
- [Copper Development Association on copper wire metallurgy](https://archive.copper.org/publications/newsletters/innovations/1997/12/wiremetallurgy.html)
