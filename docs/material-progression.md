# From ore vein to cleanroom

The player starts by looking for a good piece of rock. They end by making reliable material from ordinary feed and using it to build equipment that can see and control things they previously judged by eye. Each stage should give the player a tool that changes how they play the previous one. The [workshop roadmap](workshop-roadmap.md) describes the first playable milestone with a water-powered hammer and a rubber tree.

## Give the vein a shape

Copper and deepslate copper ore retain their vanilla IDs, placement, and base drops. Rich pockets use brighter, denser copper flecks on the ore block itself. Adjacent positions tend to share the same appearance. The rendering and loot both use the same three-dimensional position field, which repeats across world seeds. A separate world-seeded field selects malachite, chalcopyrite, or native copper.

Ordinary ore gives one mineral sample alongside vanilla raw copper, and rich ore gives two. Fortune affects the vanilla drops. Silk Touch returns the block. Ore placed through normal block placement gives ordinary drops when mined again. The texture follows its new location.

Richness represents how much copper-bearing mineral the player recovers. Finished metal purity and part condition are separate properties. Each raw mineral has one texture and no letter grade, so samples of the same mineral can stack. Previously graded samples shed their old grade when carried. [USGS deposit model](https://pubs.usgs.gov/of/1998/of98-038/pdf/manuscript.pdf)

Zinc is the first candidate when a new metal earns a recipe. Sphalerite sets up brass for pump fittings and valves, and zinc can later galvanize exposed iron or steel. Start with one zinc feedstock and an alloy job that uses it. Vanilla iron, clay, and quartz cover the other immediate needs. [USGS on zinc and sphalerite](https://pubs.usgs.gov/fs/2011/3016/pdf/fs_2011_3016.pdf), [Copper Development Association on brasses](https://archive.copper.org/publications/newsletters/innovations/2000/01/brasses.html)

## Put the good parts of manufacturing on screen

| Stage | What the player does | What they earn |
| --- | --- | --- |
| Prospect and wire a workshop | Assay two samples from one vein. Make a short lamp circuit, then test a longer run or add a load. Reroute it, draw thicker wire, or improve the feedstock. | A lamp that holds under load and a reason to measure the next batch. A fuse and an obvious hot segment make failures local and easy to diagnose. |
| Reclaim and cast | Add weighed copper or offcuts to a crucible and see the projected composition before committing the pour. Cast to a target spec with a reusable mold. | A way to rescue material and a reason to keep one clean reserve. Known-good offcuts go back into the charge. |
| Build a refinery | Set up an electrorefining cell with a copper anode and a removable cathode. Start with a small batch. Add power and a larger cell for sustained output. | Reliable high-purity feed from ordinary ore or contaminated scrap. Watch copper accumulate on the cathode. Routing current and choosing when to harvest make the machine worth attending early. Commercial cells dissolve copper from cast anodes and plate it onto cathodes. Some impurities stay in solution and some settle as sludge. [Aurubis tankhouse](https://annualreport2023-24.aurubis.com/we-secure-business) |
| Build a precision workshop | Make a temperature probe and controller, then use those to hold a seed pull steady as a silicon crystal grows. Inspect wafers before committing fabrication time. | The same equipment makes later runs reproducible. Clean wafers earn better yield and let the player build compact controller modules. |
| Fabricate chips | Select a reticle, align one layer against visible registration marks, then run a short deposition, exposure, and etch cycle. Probe a wafer map and dice it into usable chips. | A sensor chip for kiln feedback or a controller that regulates a whole line. A lower-yield wafer can still produce useful dies, and better equipment increases yield per run. [ASML fabrication overview](https://www.asml.com/en/technology/all-about-microchips/how-microchips-are-made), [NIST on yield and binning](https://www.nist.gov/system/files/documents/director/planning/report07-2.pdf) |

### Why remelting deserves its own machine

A blend sorts out an off-spec batch by dilution. Copper and impurities stay in the mass balance. For example, 3 equal mass units at 97.0% copper plus 1 at 99.9% give 4 units at 97.725%. Repeated remelting cannot exceed the cleanest input in a pure blending step. Refining can improve composition by separating impurities into another stream. Once the player has a refinery, they can choose between spending good metal to blend a batch quickly and spending machine time to recover cleaner copper.

The first crucible takes one metal and standard ingot-sized units. Give it a charge slot, a preview such as `4 copper ingots · B`, and one pour action. Each added ingot updates the preview. Players can remove an input before committing. Use a representative composition for grade-only inputs, and keep the exact blend on the molten batch. Grade-only conversion on casting must never upgrade purity through repeated cycling. Exact percentages can be optional on inspection. Save multi-metal recipes, explicit impurity panels, mass entry, and silo logistics for later. Real copper recycling includes composition adjustment after remelting and electrorefining for more contaminated feed. [Copper Development Association recycling overview](https://archive.copper.org/environment/lifecycle/ukrecyc.php)

### Three processes worth experimenting with

- **Froth flotation.** Make a shallow machine or glass column with a moving froth layer. Skim aggressively to collect more copper with more waste rock, or clean the froth and recirculate part of the tailings. The machine shows concentrate and recovery separately. Treat this as an optional industrial upgrade for sulfides after the existing roasting route gives the player a reason to care. Use one optional reagent input at most for the prototype. [Metso mineral processing handbook](https://www.metso.com/globalassets/insights/ebooks/mo-basics-in-mineral-processing-handbook_lowres.pdf?r=3)
- **Heat treatment with a test piece.** Quench and temper steel for a chosen job. Make a harder die for wear or a tougher one for impact, then show the result on an actual bench tool. Reuse the workshop hearth and a single coupon or inspection action. Apply the same idea to copper wire with annealing between difficult draws. Heat treatment changes condition. The current hammer’s grade bonus is a prototype shortcut for usable finish and should become a separate quality effect as the composition model expands. [Berkeley Lab engineering materials guide](https://medsi.lbl.gov/engineering-design-guide/materials), [Copper Development Association on wire metallurgy](https://archive.copper.org/publications/newsletters/innovations/1997/12/wiremetallurgy.php)
- **A moving hot zone in a crystal rod.** For a later specialty upgrade, show a narrow heater travelling down a rod and driving selected impurities toward one end. Inspect the rod and decide how much to trim. Another pass takes time and eventually yields diminishing returns. Treat this as a specialty route for suitable impurities. The main silicon line can compress chemical purification into a single machine, then show crystal growth, wafer slicing, and fabrication as distinct operations. Reuse quartz as the starting feed. Keep deposited patterns and alignment legible through inspection, with a sparse wafer grid for the first playable version. [Los Alamos zone refining report](https://www.osti.gov/servlets/purl/1053138), [DOE silicon supply chain review](https://www.energy.gov/cmei/systems/solar-photovoltaics-supply-chain-review-report), [ASML fabrication overview](https://www.asml.com/en/technology/all-about-microchips/how-microchips-are-made)

## Make quality easier to reproduce

Early equipment should reliably yield usable workshop material. Rich ore improves yield and saves fuel. The midgame lets the player blend known feed, reclaim scrap, and refine copper while doing something else. Late equipment automates sampling and feedback, so high quality becomes an engineering result at useful throughput. Grade S copper and chip-grade silicon should have separate specs. Semiconductor purity, crystal defects, and deliberate dopant concentration describe different requirements.

Show the progression on the machine. The early workshop has clay, soot, and exposed motion. The refinery gets clean tanks, visible electrodes, and organized pipework. The fab gets pale panels, sealed hatches, indicator lights, and glass where watching the operation helps. Each view should offer one obvious action or reason it is waiting. Use JEI for the route and inspection for the details.

Add-ons should be able to consume the same material components and common tags. Give data packs a way to declare process inputs, supported material forms, and output specs once the first copper chain exercises those contracts. Good extension hooks include alloy chemistry and heat treatment, precision optics and coatings, and high-voltage machinery. Build them on shared measurements such as composition, temperature, and part condition. A recipe can ask for the particular property that matters to it.

## Tests for the later electrical milestone

1. Mine two adjacent pockets from a vanilla copper vein. Verify that the blocks read as two different pockets and that the richer texture predicts the extra mineral sample.
2. Run equal masses through the existing copper workshop and compare recovered copper. Split one sulfide sample between direct firing and roasting to produce two wire batches for identical lamps.
3. Put the two samples under the same electrical load. Give the player a way to fix the weak run without mining again, then test how quickly they can explain the fix.
4. Build the smallest crucible that can display and verify one mass-weighted blend. Use it to save the off-spec batch and collect the result in the same form used by the workshop.

This is a proposed sequence. Grades, yields, circuit limits, and processing times should come from playtesting matched samples.
