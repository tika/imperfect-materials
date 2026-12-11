package me.swpie.impat.lab.rules;

/**
 * An always-on check. The runner creates one instance per run, calls {@link #observe} after the
 * world changes (at the start, after each action and once per tick), {@link #endOfTick} after the
 * tick's snapshot, and {@link #evaluate} once when the run finishes.
 */
public interface LabRule {
    String name();

    default void observe(RunContext run) {
    }

    default void endOfTick(RunContext run) {
    }

    RuleResult evaluate(RunContext run);

    /** For a rule that reports more than one line. */
    default java.util.List<RuleResult> evaluateAll(RunContext run) {
        return java.util.List.of(evaluate(run));
    }
}
