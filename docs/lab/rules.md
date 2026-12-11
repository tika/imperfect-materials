# Always-on rules and probes

Every Lab scenario gets these checks with no per-scenario code. They live in
`src/lab/java/me/swpie/impat/lab/rules/`. Each rule implements `LabRule`: it observes the run through
`RunContext` and returns one or more `RuleResult` lines (name, pass or fail, and a detail).

```
./gradlew labRun                      # every scenario, its probe runs and their rule lines
./gradlew labRun -Pscenario=<name>    # one scenario and its probe runs
./gradlew labSelfTest                 # the harness self-tests (also part of check, so build)
```

Each run, whether a scenario or a probe run, is its own GameTest batch, so runs execute one after another.
That keeps log lines, explosions and loose items of one run away from the others.

## Rules

| Rule | What it checks |
|------|----------------|
| `item_conservation` | Items at the end equal the items at the start, minus what the scenario's `transforms` consume, plus what they produce. Counts the player's inventory, loose drops in the test area, every `Container` block entity and the declared `item_fields` of machines. |
| `save_reload_consistency` | Each time a block entity's saved data changes, a fresh unattached instance loaded from it saves the same data (as when a chunk loads). Each `save_reload` copy keeps producing the same events, inventory and drops as its source. |
| `client_agreement` | The main player's client, rebuilt only from the clientbound packets sent to it, agrees with the server. See below. |
| `no_error_log` | Nothing is logged at ERROR or FATAL while the run is in progress. |
| `scenario_execution` | Reported only when the run throws (a crash); the run stops there. |

### client_agreement

`ClientView` listens to every packet the server sends the scenario's player (the packet capture mixin) and
builds what a client would know, without client classes:

- blocks: chunk data (`ClientboundLevelChunkWithLightPacket`, decoded section by section), block and
  section updates, forgotten chunks;
- block entities: the update tag in the chunk data and `ClientboundBlockEntityDataPacket`. A block change to
  a different block gives the client a fresh, empty block entity, as `LevelChunk.setBlockState` does;
- item entities: spawns, their item stack from entity data, and removals;
- the player's inventory: inventory menu contents and slot updates, and `ClientboundSetPlayerInventoryPacket`.

The lab player acknowledges chunk batches, as a real client does, so the server keeps sending chunks.

At the end of every tick the rule compares that view with the server for every block in the test area, every
block entity there (the server side is `getUpdateTag`, which is what a client is meant to have), every item
entity seen in the area and every inventory slot. The server sends changes on the next tick, so the client
passes if it matches the server either now or at the end of the previous tick. The first tick only records
the server, since the fixture was just built. A divergence must also last: two interactions in one tick can leave
the client holding the state between them, which the server sends mid-tick and corrects on the next tick (it does
the same for a real player). So a divergence fails the rule only if the same key still diverges one tick later.
The failure names the tick it was first seen, what diverged, where, and both values:

```
client_agreement: FAIL (first divergence at tick 11, block entity [1, 1, 1]: client has {uses:0}, server has {uses:1} (still diverged at tick 12))
```

Moving pistons (`minecraft:piston` block entities) are skipped; their client copy is animated, not synced.
Because of the one-tick allowance, a missed sync in the scenario's final tick cannot be seen. If that
matters, end the scenario with a short `wait`.

## Opting out

A scenario may skip a rule or a probe only with a written reason:

```json
"rule_opt_outs": {
  "client_agreement": "the machine animates on the client; sync is covered by its own scenario",
  "piston": "the block is part of a multiblock that a piston cannot reach in this layout"
}
```

Names are the rules above (except `scenario_execution`) and the probe names below. An unknown name or an
empty reason stops the server at startup. An opted-out rule still prints a line: `name: PASS (opted out: reason)`.

## Probes: derived runs

For every block a scenario places whose block is an `EntityBlock` with a block entity (mod blocks and vanilla
alike), the Lab derives six runs, named `<scenario>/<probe>` (or `<scenario>/<probe>-<block>` when a scenario
has several such blocks). Their output is in `build/lab/runs/<scenario>/<probe>/summary.md`.

The probe acts at the probe tick: `probe_at` in the scenario, or by default five ticks after the scenario's
last timed action other than `save_reload` (tick 65 for `bloomery_malachite`, while it is firing).

| Probe | What it does |
|-------|--------------|
| `hopper_in` | Places a hopper above the block (or beside it, facing in) loaded with the scenario's starting items. |
| `hopper_out` | Places a hopper below the block. An empty vanilla container is first seeded with the starting items. |
| `piston` | Places a piston beside the block, pushing it, and powers it. A block the piston may not move must stay put. |
| `explosion` | Sets off a power 3 explosion in a free position next to the block. Loose items already on the ground are set aside first, since explosions destroy item entities. |
| `break` | The scenario's player breaks the block. Whatever it holds must drop exactly once. |
| `chunk_reload` | Unloads and reloads every block entity in the test area as a chunk unload and load would (`onChunkUnloaded`, `setRemoved`, then `BlockEntity.loadStatic` from the full saved data and `addAndRegisterBlockEntity`), then runs the rest of the scenario. |

All but `chunk_reload` replay the scenario's timed actions before the probe tick (no `save_reload`, no
expectations), act, wait 40 ticks and then report:

- `probe_item_conservation`: the items after equal the items before the probe, or differ by some set of the
  declared transforms (in case the machine finishes during the wait);
- `probe_no_duplication`: no item count rose beyond what the declared transforms produce.

Items of the fixture's own blocks (the machine, hoppers, pistons, the redstone block) are not counted, since
breaking or blowing up a block turns it into an item or into nothing. Loose items are counted in a box eight
blocks wider than the test area, because explosions throw them. The other always-on rules still apply. A
probe that finds no free position for its hopper or piston fails and says so.

`chunk_reload` keeps the scenario's expectations and all rules, and adds `probe_chunk_reload` (the reload
itself: saved data must be the same before and after). The state must survive: the scenario's own
expectations must still pass.

## Self-tests

`lab/scenarios/selftest/` holds scenarios built on planted-bug blocks (`impmat_lab:*_crate`, in
`src/lab/java/me/swpie/impat/lab/selftest/`; lab source set only, never in the mod jar). Each declares the
rules that must fail and a fragment of the detail each must contain:

```json
"expect_failures": {
  "client_agreement": "block entity [1, 1, 1]: client has {uses:0}, server has {uses:1}",
  "break/probe_no_duplication": "gained 1 × minecraft:apple"
}
```

A key `<probe>/<rule>` applies to that probe run. A self-test passes when exactly the listed rules fail with
those fragments and every other rule passes. `crate_control` is a correct crate and must pass everything.

| Self-test | Planted bug | Rule that catches it |
|-----------|-------------|----------------------|
| `free_item` | using the crate gives a diamond from nothing | `item_conservation` |
| `dupe_on_save` | the crate saves double what it holds | `save_reload_consistency` |
| `no_sync` | client data changes without being sent | `client_agreement` |
| `error_log` | using the crate logs an error | `no_error_log` |
| `crash` | using the crate throws | `scenario_execution` |
| `double_drop` | contents drop twice when removed | `break` and `explosion` probes |
| `leaky` | hands items to a hopper without removing them | `hopper_out` probe |
| `hungry` | voids what a hopper puts in | `hopper_in` probe |
| `fragile` | pops when pushed and drops its contents twice | `piston` probe |
| `unload_drop` | drops a copy of its contents when its chunk unloads | `chunk_reload` probe (`item_conservation`) |

`./gradlew labSelfTest` runs them on their own GameTest server (`run/lab-selftest`, output in
`build/lab/selftest-runs/`), and fails if any does not fail as intended. `check` depends on it.

## Output and the v1 reference

The single-machine report (`machine_reference`, used by `lab/references/bloomery_malachite.md`) shows only
the rules it always showed. Rules added since are written to `rules.md` beside `summary.md`, and `labRun`
prints both. Probe runs are never compared with a reference.

## Running scenarios from code

`ScenarioRunner.start(scenario, helper, results -> ...)` runs a `Scenario` built in code inside a GameTest and
hands over every `RuleResult` when the run ends; `runner.results()` returns them afterwards (null while
running). `Scenario` has a constructor without the opt-out, probe and self-test fields.
