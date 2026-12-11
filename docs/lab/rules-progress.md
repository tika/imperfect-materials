# Always-on rules: progress note

Written at the halfway point of stream C (about 20 minutes in; the work went faster than the time box).

## Works

- The rules are extracted into `me.swpie.impat.lab.rules` behind `LabRule` and `RunContext`, with identical
  output (`lab/references/bloomery_malachite.md` unchanged, same `labRun` rule lines).
- `client_agreement`: a packet-only client view (chunks, block and block entity updates, item entities,
  inventory) is compared with the server at the end of every tick. Both scenarios pass.
- Probe runs (`hopper_in`, `hopper_out`, `piston`, `explosion`, `break`, `chunk_reload`) are derived for every
  block with a block entity and named `<scenario>/<probe>`. All 12 pass for the two scenarios.
- `no_error_log`, with each run in its own GameTest batch.
- Opt-outs with written reasons (`rule_opt_outs`).
- Self-tests: ten planted bugs plus a control in `lab/scenarios/selftest`, all caught as intended;
  `labSelfTest` is part of `check`.
- Public entry point for stream D: `ScenarioRunner.start(Scenario, GameTestHelper, Consumer<List<RuleResult>>)`.

## Left

- Run the full definition of done (`build labRun labClientRefs labServerSmoke labReleasedJar`) and check
  the jar for lab classes.
- Measure `labRun` time against the commit before this stream.

## Final state

All of the above is done. `./gradlew build labRun labClientRefs labServerSmoke labReleasedJar` passes
(build now includes `labSelfTest`: 24 self-test runs), the reference is unchanged, every existing scenario
and its 12 probe runs pass all rules, and the mod jar contains no lab classes. `labRun` takes about 10 to 11 s
warm, against 8 to 9 s before (15 runs instead of 2, one batch each). No mod bugs were found.
