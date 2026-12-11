package me.swpie.impat.lab.rules;

import java.util.List;

/** The always-on rules every run gets, in report order after the scenario's own expectations. */
public final class Rules {
    private Rules() {
    }

    public static List<LabRule> always() {
        return List.of(new ItemConservationRule(), new SaveReloadRule(), new ClientAgreementRule());
    }
}
