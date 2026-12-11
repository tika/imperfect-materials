# Lab run: bloomery_malachite

A survival player loads raw malachite into a bloomery, fires it with charcoal, pumps the bellows once and collects the bloom. At tick 80 the bloomery is saved and loaded into a second one, which must finish the same way.

## Key moments (main bloomery)

| Tick | Event |
|---:|---|
| 0 | Block state: lit=false, ready=false |
| 5 | Player: inspect empty |
| 5 | Overlay `machine.impmat.bloomery_feed`: "Add copper ore or roasted dust" |
| 10 | Player: load raw malachite |
| 10 | Sound `minecraft:block.decorated_pot.insert` at [0.0,0.0,0.0] |
| 10 | Overlay `machine.impmat.bloomery_fuel`: "Add charcoal" |
| 20 | Player: fire with charcoal |
| 20 | Sound `minecraft:item.flintandsteel.use` at [0.0,0.0,0.0] |
| 20 | Block state: lit=true, ready=false |
| 40 | Player: pump bellows |
| 40 | Sound `impmat:block.bloomery.draft` at [0.0,0.0,0.0] |
| 40 | Particles `minecraft:campfire_cosy_smoke` ×3 at [0.5,2.04,0.5] |
| 60 | Player: inspect while firing |
| 60 | Overlay `machine.impmat.reducing`: "Firing · 18%" |
| 80 | Player: save and load into a fresh bloomery |
| 290 | Sound `impmat:block.copper_furnace.ready` at [0.0,0.0,0.0] |
| 290 | Particles `minecraft:poof` ×6 at [0.5,2.03,0.5] |
| 290 | Block state: lit=false, ready=true |
| 290 | Player: collect bloom |
| 290 | Block state: lit=false, ready=false |

## Final outputs

- Collected: impmat:copper_bloom, purity 0.55 (grade D)
- Ready at tick 290 (fired at 20, expected 290 ± 2)
- Timeline: 512 events, schema v1

## Rules

- bloom_purity: PASS (expected a copper bloom at purity 0.55, got impmat:copper_bloom, purity 0.55 (grade D))
- ready_tick: PASS (ready at tick 290, expected 290 ± 2)
- no_duplication: PASS (in: 1 raw_malachite + 1 charcoal; declared: 1 charge + 1 charcoal -> 1 copper_bloom; left over: 0 raw_malachite, 0 charcoal; out: 1 copper_bloom)
- save_reload_equivalence: PASS (saved at tick 80; saved data reloads unchanged; 216 events after the save match; result matches)
