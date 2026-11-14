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

## From a hand crank to an ironworks

Here the workshop means the player's own bloomery, campfire, and trip hammer. It can be three machines outdoors. The roasting oven is the optional route for sulfur-rich copper ore. The first thing the player automates should be a job they have already done by hand.

| Stage | What the player builds | What it changes |
| --- | --- | --- |
| Hand forge | Use vanilla iron for the first tools and the current copper route for the first worked metal. Add a reusable mold and a clay crucible when a batch is worth pouring. | Hand tools make individual parts. Cast a pump housing to get a complex shape or work a bar for something that takes a hammer blow. |
| Water-powered forge | Place a waterwheel beside flowing water and fit a cam drive to the existing trip hammer. The cam drives the strokes and the player supplies the hot workpiece. | The player can batch work at the same station and can see what the wheel is powering. Begin with one directly attached drive. Shafts and belts can follow when there are multiple machines worth driving. |
| Small mill | Add visible rollers with a replaceable die. Start with one flat stock output that goes into an actual machine. Add round or drawing tools as downstream recipes need them. | The player can feed stock and see a strip come out. A cold bar or an overly tight gap stalls the rollers and can be backed out. This is an upgrade in consistency and throughput. |
| Foundry | Use the kiln for refractory lining, then build a larger furnace and a casting bed. Start with copper casting at scale or an iron casting for mill frames. Make a larger version of a part the player has already used. | A tap hole and channels give the player a reason to lay out a casting floor. Cast iron is useful for housings and frames. Steel tooling can follow when wear or impact makes the distinction matter. |
| Industrial line | Feed a heated holding vessel into a casting station and have the mill take its output. A forced-air furnace makes bigger heats practical. Add copper electrorefining when fine wire or contacts create a demand for consistently clean copper. | Running a line requires keeping feed, heat, and drive steady. Scale comes from connecting familiar operations. Industrious players can set up sampling, temperature control, and local stops before electronics automate them. |

The Saugus ironworks is a useful model. A water-powered trip hammer consolidates hot iron, and a separate mill rolls heated bars into flats. A full modern steel route eventually needs a steelmaking step after the blast furnace because the furnace produces high-carbon iron. The early game can pair cast frames and worked tools with distinct uses and defer the converter. [Saugus forge](https://www.nps.gov/places/forge.htm), [Saugus rolling and slitting mill](https://home.nps.gov/places/mill.htm), [worldsteel process diagram](https://worldsteel.org/wp-content/uploads/steelmaking-process.pdf?x65430=)

## From shaft power to electricity

The standalone waterwheel starts as the mechanical drive for the existing trip hammer. Keep the first version to flowing water, a visible axle, and a directly attached load. Later, put a small dynamo on that same drive. The machine shows the shaft and copper windings, and the housing has a clearly marked electrical output. Wind the coil with drawn copper and use the rubber route for cable insulation. Mechanical drive is useful while learning the early machines. Electricity becomes useful when the load is far away, needs steady power, or depends on an electrical process such as copper electrorefining. [Smithsonian on early generators](https://www.americanhistory.si.edu/lighting/scripts/s19a.htm)

Use NeoForge's standard energy capability at machine ports and label storage and transfer FE and FE/t. On the pinned NeoForge 26.3 build, the block interface is `Capabilities.Energy.BLOCK` with an `EnergyHandler`. Any same-version machine, cable, generator, or battery implementing that capability can connect on a compatible face. Do not require our generator or our cable to run an FE machine. Redstone can switch a machine or reset a breaker. [NeoForge capabilities documentation](https://docs.neoforged.net/docs/inventories/capabilities/), [Team CoFH on RF and Forge Energy](https://teamcofh.com/faq/)

Use one electrical tier for the first release. A short insulated copper run should light one lamp reliably. A longer run or a second load reveals the cable's transfer limit. Give the cable a visible heat cue and let a resettable breaker cut the branch if it stays overloaded. Make the fix legible with a shorter run, thicker cable, or better conductor. Test the short run with one cable type before adding variants. Use the energy actually transferred to estimate losses and heating in our cable. A fixed nominal voltage can make throughput a stand-in for current in this approximation. Keep cable rating and heat on our network, and report power availability independently of any process-specific material requirements. [OpenStax on wire resistance](https://openstax.org/books/university-physics-volume-2/pages/9-3-resistivity-and-resistance), [OpenStax on resistive heating](https://openstax.org/books/university-physics-volume-2/pages/9-5-electrical-energy-and-power)

Create can supply the rotational network when a compatible version and adapter exist. The optional integration should let a Create shaft drive our dynamo or hammer through the appropriate coupling, and let Create or third-party generation reach our machines through FE where supported. Keep the standalone wheel useful on its own. Leave general-purpose gearboxes, shaft routing, and mechanical stress to Create in mixed packs. Validate the bridge against a shared Minecraft and loader version before promising it. [Create's kinetic network](https://github.com/Creators-of-Create/Create/wiki/Generate-and-Convey)

The first electrical test is a dynamo, one cable run, and one lamp. Check it with an independent FE source and sink, then add the overload experiment. The first industrial load should be the electrorefining bath, where the player can see copper deposit as power is supplied.

## A rubber tree with a job

Add a rubber tree inspired by *Hevea brasiliensis* in warm, wet biomes. Give it a tall pale trunk and a light canopy, with a diagonal cut and a visibly filling cup on a tapped trunk. The player fits a tap, collects the latex, and comes back after it refills. A sapling lets them bring the supply home, and the prototype can reuse ordinary wood recipes while the tree earns its place through tapping. A test world should include a local sapling so the process can be evaluated independently of exploration.

Use a heated mold at the bench to turn latex into one rubber part, initially a **gasket for a water pump**. Let the player see water leak at the pump until the gasket is fitted. The pump can feed a mill cooling loop or move water back up to a service tank using a separate drive. The waterwheel continues to depend on an external water supply. A reinforced drive belt is a follow-up if remote drive is useful, and cable jackets are a follow-up when electrical machines arrive. This gives the tree a purpose before the player has a generator.

Real rubber preparation can involve coagulating latex, rolling it into sheets, and drying it. Vulcanization is a separate curing operation. The first recipe compresses preparation and curing into one bench operation. Natural rubber is an elastomer. For rigid plastic, a later hot press could cure a Bakelite-style phenolic resin into electrical terminal blocks or switch housings. An even later thermoplastic line can extrude cable jackets and remelt clean production offcuts. Keep these as routes to useful parts, with distinct properties and feedstocks. [Rubber Research Institute of Sri Lanka on rubber sheet production](https://www.rrisl.gov.lk/subState_s.php?id=17), [ACS on Bakelite](https://www.acs.org/education/whatischemistry/landmarks/bakelite.html), [ACS research on recyclable thermoplastic cable insulation](https://pubs.acs.org/doi/10.1021/acsapm.0c00320)

## First playable milestone

Hand-crank one hot bloom, then connect the waterwheel and run another through the same hammer. Tap one rubber tree and make the gasket for the first pump. Test whether a player can tell where to put the bloom, what drives the hammer, and where the pump is leaking from the models and sounds. Furnace automation, the lamp circuit, and eventually wafer fabrication can build on the parts and controls this introduces.

## Rules for prototypes

- **Expose one meaningful variable first.** Give the player a readable outcome before introducing impurity species, detailed heat curves, or wear.
- **A process failure should create a decision.** Reheat a cold bloom, blend a borderline batch, swap insulation, or fix a fuse. Let the player see what happened and recover useful material when it fits the process.
- **Retire repetitive hand work through upgrades.** A manual bellows is a good first interaction. A mechanical drive or regulated draft is a good reward once the player can demonstrate the process.
- **Track the property that actually changed.** Store chemistry, temperature, and condition independently as the simulation grows. Label a gameplay simplification when it compresses several metallurgical steps into one.
- **Test contrast with matched samples.** Use the same feedstock and compare direct versus roasted, cold versus hot, then thin versus thick wire under the same load. Observe the machine, the GUI, and the resulting item.

Once electrical power arrives, test whether a player can explain why the first wire failed and improve it on a second attempt.
