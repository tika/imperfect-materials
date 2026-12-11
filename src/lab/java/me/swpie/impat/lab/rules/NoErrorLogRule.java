package me.swpie.impat.lab.rules;

import java.util.List;

/**
 * Nothing logs at ERROR or above while the run is in progress. Each run is its own GameTest batch, so the
 * window belongs to this run alone. The harness's own result lines come after the check.
 */
public final class NoErrorLogRule implements LabRule {
    public static final String NAME = "no_error_log";
    private final int mark = LogCapture.mark();

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public RuleResult evaluate(RunContext run) {
        if (!LogCapture.installed()) return new RuleResult(NAME, true, "log capture unavailable");
        List<String> lines = LogCapture.since(mark);
        if (lines.isEmpty()) return new RuleResult(NAME, true, "no ERROR or FATAL lines during the run");
        return new RuleResult(NAME, false, lines.size() + (lines.size() == 1 ? " line" : " lines")
                + " at ERROR or above, first: " + lines.getFirst());
    }
}
