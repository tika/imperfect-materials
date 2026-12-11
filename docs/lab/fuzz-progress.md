# Fuzzer progress note (stream D, halfway)

Written about halfway through the time box. See `fuzz.md` for the user documentation.

## Done

- `Scenario.fromJson` and one entry point in `ScenarioRunner` (`run(scenario, helper, results)`) that returns every
  rule result. Nothing else in the runner was restructured.
- Generator, model, arena (8 parallel slots in one GameTest server), shrinker, `labFuzz` and `labFuzzQuick`, CI step.
- Planted bug (`impmat_lab:dupe_box`), found from seed 7 and shrunk from size 17 to 5.
- About 100 scenarios per second; the quick mode takes about 30 s in total.

## Found

- Harness bug, fixed in a separate commit: the reload mirror shared the main player's item stacks.
- Real mod bug, not fixed: the trip hammer does not save heat or the strike cooldown. Two shrunk scenarios are in
  `lab/scenarios/found/`.
- Four comparison artefacts in the runner and recorder (previously worked around in `Model`) have now been resolved at
  the source and their `Model` workarounds removed (see `fuzz.md` "Harness findings").

## Next

- Definition of done: `build labRun labClientRefs labServerSmoke labReleasedJar`, the bloomery reference, and no lab
  classes in the jar.
- After the merge with stream C, the new rules are picked up through the entry point, and the four comparison
  artefacts have been fixed in `ScenarioRunner`, `LabRecorder`, and `ClientView`.
