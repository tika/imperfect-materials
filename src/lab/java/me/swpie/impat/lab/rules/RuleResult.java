package me.swpie.impat.lab.rules;

/** One rule's verdict for a run: a name, pass or fail, and a readable detail line. */
public record RuleResult(String name, boolean passed, String detail) {
    @Override
    public String toString() {
        return "%s: %s (%s)".formatted(name, passed ? "PASS" : "FAIL", detail);
    }
}
