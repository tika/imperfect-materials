package me.swpie.impat.lab.rules;

import me.swpie.impat.lab.Scenario;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/** The always-on rules every run gets, in report order after the scenario's own expectations. */
public final class Rules {
    /** Names a scenario may opt out of: the always-on rules and the probes. */
    public static final Set<String> OPTIONAL = Stream.concat(
            Stream.of(ItemConservationRule.NAME, SaveReloadRule.NAME, ClientAgreementRule.NAME, NoErrorLogRule.NAME),
            ProbeRule.KINDS.stream()).collect(Collectors.toUnmodifiableSet());

    private Rules() {
    }

    /** The rules for the base scenario, with no probe. */
    public static List<LabRule> always() {
        return List.of(new ItemConservationRule(), new SaveReloadRule(), new ClientAgreementRule(), new NoErrorLogRule());
    }

    /**
     * The rules for one run. A derived probe run that stops after its probe replaces item_conservation, which
     * describes the whole scenario, with the probe's own balance. Opted-out rules report their reason instead.
     */
    public static List<LabRule> forRun(Scenario scenario) {
        var rules = new ArrayList<LabRule>();
        for (LabRule rule : always()) {
            if (scenario.probe() != null && !ProbeRule.keepsScenario(scenario.probe().kind())
                    && rule.name().equals(ItemConservationRule.NAME)) continue;
            rules.add(scenario.optedOut(rule.name()) ? new OptedOut(rule.name(), scenario.optOuts().get(rule.name())) : rule);
        }
        if (scenario.probe() != null) rules.add(new ProbeRule(scenario.probe()));
        return rules;
    }

    private record OptedOut(String name, String reason) implements LabRule {
        @Override
        public RuleResult evaluate(RunContext run) {
            return new RuleResult(name, true, "opted out: " + reason);
        }
    }
}
