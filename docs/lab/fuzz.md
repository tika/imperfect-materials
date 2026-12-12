# Lab fuzzer

The fuzzer generates random Lab scenarios from a seed, runs them headless in one GameTest server against the
always-on rules, and shrinks every failure to a small scenario in the same JSON format as `lab/scenarios/*.json`.

Code: `src/lab/java/me/swpie/impat/lab/fuzz/`. Gradle: `gradle/lab-fuzz.gradle`.

## Modes

```sh
./gradlew labFuzz -Pseed=1 -Pruns=4000        # long run against the mod's blocks
./gradlew labFuzz -Pseed=1 -Pindex=280        # reproduce one run, then shrink it if it fails
./gradlew labFuzz -Preplay=lab/scenarios/found/save_reload_consistency-f98a92db.json
./gradlew labFuzzQuick                        # fixed seed, about 30 s including the boot (CI)
```

Every Gradle run ends by printing the summary from `build/lab/fuzz/<long|quick>/summary.md`: runs, failures per
rule (with the indices and the block kinds in the failing runs), each shrink's size before and after, where the
shrunk file went, the failure text, timing and throughput. The run fails (non-zero exit) on a *new* failure, a flaky
failure, or a failed self-test.

| Property | Default | Meaning |
|---|---|---|
| `-Pseed` | 1 | Seed of the campaign |
| `-Pruns` | 200 | Number of generated scenarios (indices `0..runs-1`) |
| `-Pindex` | | Run only this index; also writes its scenario to `build/lab/fuzz/long/case-<seed>-<index>.json` |
| `-Preplay` | | Run one scenario file once, no generation and no shrinking |
| `-Pexclude` | | Comma-separated block kinds never to place, e.g. `hammer`, to fuzz around a known bug |
| `-Pselftest` | false | Also run the planted-bug self-test first |
| `-Pmod` | true | Run the campaign against the mod's blocks |
| `-Pparallel` | 8 | Scenarios running at the same time |
| `-PshrinkBudget` | 240 | Most runs spent shrinking one failure |
| `-PshrinkPerRule` | 1 | Failures shrunk per failing rule (the rest are listed by index) |

`labFuzzQuick` is fixed: the self-test (seed 7, 40 runs), then 1500 mod runs from seed 20261211, shrink budget 160.
CI runs it after `labRun` (`.github/workflows/build.yml`) and uploads `build/lab/fuzz/quick/` and
`lab/scenarios/found/` on failure. It is not part of `check`, which stays free of game boots.

### Throughput

Measured on the Apple M3 Max described in `measurements.md`, with other agents loading the machine:

- About 100–120 scenarios per second with 8 in parallel (average 12 actions, up to 150 ticks each). Under heavy load
  (load average near 30) it dropped to about 40 per second.
- `labFuzzQuick`: about 30 s wall time in total, of which about 6 s is the server boot and 15–18 s the 2000 runs
  (self-test, campaign and shrinking).
- Shrinking takes 100–170 runs, 1–4 s per failure.

## How a run works

`./gradlew labFuzz` starts a GameTest server (`runLabFuzz`) with `-Dlab.fuzz=true` and `--tests impmat:fuzz`.
Only fuzz runs register the fuzz GameTests and the planted block, so `labRun`, the engine and the mod jar are not
affected.

- `impmat:fuzz` is the driver test (`FuzzDriver`). It generates the programs, runs them, shrinks failures, writes the
  files and the summary, then passes or fails.
- `impmat:fuzz_case` is one generated scenario. The `Arena` places a copy of the empty Lab structure in each of 8
  slots, 40 blocks apart, and ticks those GameTests itself. When a slot finishes it is cleared and takes the next
  scenario, so thousands of scenarios share one boot.
- Each case runs through `ScenarioRunner.run(Scenario, GameTestHelper, Consumer<List<RuleResult>>)`, the one entry
  point the fuzzer adds to the runner. It reports every rule result, so new always-on rules (stream C) are checked
  without changes here. A crash is reported as a failed `scenario_execution`.
- A run is identified by (seed, index). Each index has its own random stream, so run 280 is the same whether you
  run 300 scenarios or only `-Pindex=280`.

## Generator vocabulary

Blocks (`Kind`), placed anywhere in the 5×4×3 arena where they fit:

| Kind | Block | Notes |
|---|---|---|
| assay | `impmat:assay_block` | Use plays a sound |
| roaster | `impmat:roasting_oven` | Item fields `charge`, `output` |
| bloomery | `impmat:bloomery_brick` | Placed with its shaft above; item fields `charge`, `output` |
| hammer | `impmat:trip_hammer` | Crank at the position, anvil one block south, declared as `<name>_anvil`; item field `workpiece`. Usually gets a campfire next to the anvil |
| waterwheel | `impmat:waterwheel` | Block entity (`spinning`, `cycle_ticks`); use shows status message, broken with pickaxe, reloaded |
| water_pump | `impmat:water_pump` | Item field `gasket`; use with rubber gasket seals, sneak-use removes gasket, broken with pickaxe, reloaded |
| chest, barrel | `minecraft:chest`, `minecraft:barrel` | Placed, used (menu opens and closes immediately), broken and reloaded; chests keep the cell above clear so the lid can open |
| campfire | `minecraft:campfire` | Heat for hammers; never broken |
| dupe box | `impmat_lab:dupe_box` | Self-test only |

Items, in hotbar slots 0–8: iron pickaxe, charcoal, coal, raw malachite, raw chalcopyrite, raw native copper,
roasted copper dust and copper bloom, mostly ones that do something to the placed blocks.

Actions, 2–12 per scenario, at ticks 1–140 in order, often several on one tick:

- `use` and `sneak_use` with a slot: load or fire a furnace, pump the bellows, take the charge back, load the anvil,
  crank the hammer, take the workpiece back, put items into the dupe box
- `break` with a slot (drops depend on the held tool)
- `save_reload` into a free spot, with the copy offsets the block needs (a bloomery's shaft, a hammer's anvil and
  the campfires that heat it)
- `wait` for a condition that already holds (a fired furnace is lit, or the block is there or gone)

Insert and take on vanilla containers are not in the vocabulary: the scenario format has no action for them, and
adding one means changing the runner. Using a machine with an item is the insert; sneak-use or an empty hand is the
take.

### Valid by construction

`Model` is a small interpreter of the blocks above. The generator draws one step at a time and keeps it only if the
model accepts the program so far, and the shrinker skips candidates the model rejects. For an accepted program the
model derives what the JSON must declare:

- `transforms`: fuel burnt when a furnace fires, the bloom turned into an ingot on the hammer's fourth strike, and
  block items dropped by breaks (with a pickaxe where the block needs one; a campfire drops charcoal)
- `item_fields` for the machines, `copy_offsets` for reloads, and wait conditions

It tracks the inventory slot by slot, including where returned items go (`Inventory.placeItemBackInInventory`), so
it knows what each action holds. Where an outcome depends on details it does not model, it rejects the program:

- Runs end by tick 150, before the shortest furnace batch (200 ticks) could finish, so furnace output never appears.
- A crank 5–7 ticks after a strike: whether the 6-tick cooldown has run out depends on tick order.
- Two ingots in the inventory: their grades are not modelled, so they might not stack.

It also keeps reload copies in equivalent surroundings so the always-on rules can compare them fairly:

- Hammer copies have the same campfire adjacency as the original (an adjacent campfire heats the anvil).
- Chests (and their reload copies) keep the cell directly above them clear inside the arena, so the lid is not blocked
  by another block or the GameTest barrier ceiling.

## Shrinking

`Shrinker` is greedy delta debugging. From the current failing program it proposes, in order:

1. removing chunks of actions (half of them, then quarters, down to single actions)
2. removing a block with every action on it
3. removing an inventory stack
4. reducing a stack's count (to 1, to half, by one)
5. moving actions earlier (the whole sequence to tick 1, then closing or halving each gap)
6. turning a `sneak_use` into a `use`
7. canonical forms that are not smaller: blocks renamed `b0, b1, ...`, stacks moved to slots `0, 1, ...`, the layout
   moved towards the arena's corner. These make the same bug found from different seeds more likely to shrink to the
   same file.

Candidates run 8 at a time. The first in this order that still fails **the same rule** (the first failing rule of
the original run) becomes the current program, and the proposals start again. Shrinking stops when no candidate
fails or the budget is spent. Before shrinking, the original is run once more; if it passes, it is reported as flaky
and not shrunk.

## Where shrunk scenarios go

- Mod campaigns: `lab/scenarios/found/<rule>-<hash>.json`. The hash is the first 8 hex digits of the SHA-256 of the
  scenario without its `description` and `comment`. The `comment` names the seed, index, vocabulary, rule, the
  original and shrunk sizes, and the command that reproduces the original run. Edit the `description` to record a
  diagnosis; the file name does not change.
- If that file already exists, the failure is **known**: it is listed in the summary but does not fail the run.
  This keeps CI green while a reported bug is open, and still fails on anything new. Delete the file once the bug
  is fixed, or keep it and replay it as a regression check.
- Self-test results go to `build/lab/fuzz/<mode>/selftest/`, never to `found/`.
- `lab/scenarios/found/` is a subdirectory, so `labRun` and the engine do not load these scenarios. Run one with
  `./gradlew labFuzz -Preplay=lab/scenarios/found/<file>.json`, or copy it into `lab/scenarios/` to make it a
  regular scenario.

Every case's report and timeline are written to `build/lab/fuzz/<mode>/runs/fuzz_slot_<n>/`, overwritten by the
next case in that slot. Reproduce a single run (`-Pindex`) or replay a file to see its own report there.

## Self-test (planted bug)

`me.swpie.impat.lab.fuzz.planted.DupeBox` registers `impmat_lab:dupe_box`, only in fuzz runs and only in the lab
source set. Use it with an item to put one in; sneak-use to take everything back; break it and it drops what it
holds. The planted bug: a box loaded from saved data drops its contents twice.

The self-test campaign generates from the dupe box, a chest and an assay block. It passes only if it finds a
`save_reload_consistency` failure, shrinks it to size 6 or less, and the shrunk scenario still fails. From seed 7
it finds the bug in 2 of 40 runs and shrinks index 14 from size 17 (2 blocks, 3 stacks with 10 items, 12 actions
up to tick 91) to size 5 in 130 runs: the box, one charcoal, then `save_reload`, `use` (insert) and `break`. That
is the smallest scenario that shows the bug.

## Findings so far

Mod bugs found by the fuzzer and fixed (promoted to regression scenarios in `lab/scenarios/`):

- Fixed: `TripHammerEntity` previously saved workpiece, strikes and quality but not `heat`, `cooldown` or `hotStrike`.
  It now persists all three (and calls `setChanged()` when heat or cooldown changes during ticks). Covered by
  `trip_hammer_reload_heat.json` and `trip_hammer_reload_cooldown.json`.
- Fixed: `CopperFurnaceEntity` and `TripHammerEntity` previously returned items with
  `Inventory.placeItemBackInInventory(stack, Prediction.SERVER_ONLY)`, which sent an immediate out-of-band slot packet
  without updating the menu's remote slot, causing a client/server inventory desync when a same-tick reload restored the
  prior count. They now pass `shouldSendSetSlotPacket = false` so `broadcastChanges` keeps client and server in sync.
  Covered by `bloomery_same_tick_sync.json`.

Harness findings:

- Fixed: the reload mirror shared the main player's `ItemStack` objects (`Inventory.replaceWith`), so a mirrored
  action spent the main player's items and `item_conservation` failed for any use with an item after a
  `save_reload`. The runner now copies the stacks.
- Fixed: container menus opened by `use` (chests, barrels) previously stayed open and closed later by distance at
  different ticks for the main and reload players; `ScenarioRunner.interact` now closes any opened container menu
  immediately, and `ClientView` tracks open container menus from `ClientboundOpenScreenPacket` /
  `ClientboundContainerClosePacket` so player inventory updates sent through non-inventory menus stay in sync.
- Fixed: repeated `save_reload` of one block (or saving a block already copied by another reload) previously recorded
  an asymmetric `action` event on the original; `ScenarioRunner.comparableEvents` now skips `save_reload` harness
  meta-actions.
- Fixed: `LabRecorder` now extends vertical effect bounds by 2 blocks above the structure so smoke and poof particles
  from a bloomery at `y = 2` stay recorded.
- Relaxed in `Model`: all four workarounds above (plus the same-tick mirrored action limit, which is safe because
  `comparableEvents` projects each target independently and `snapshot()` runs after each tick's actions) have been
  removed. Chests still require an unobstructed cell directly above them inside the arena so original and copy have the
  same lid clearance.
