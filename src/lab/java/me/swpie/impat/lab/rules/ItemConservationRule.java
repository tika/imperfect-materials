package me.swpie.impat.lab.rules;

import me.swpie.impat.lab.Scenario;
import net.minecraft.resources.Identifier;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.TreeMap;

/** Items at the end equal the items at the start, minus what the declared transforms consume, plus what they produce. */
public final class ItemConservationRule implements LabRule {
    public static final String NAME = "item_conservation";

    public record Balance(Map<Identifier, Long> consumed, Map<Identifier, Long> produced,
                          Map<Identifier, Long> expected, Map<Identifier, Long> actual) {}

    @Override
    public String name() {
        return NAME;
    }

    public static Balance balance(RunContext run) {
        Map<Identifier, Long> expected = new TreeMap<>(run.initialCounts());
        Map<Identifier, Long> consumed = new LinkedHashMap<>();
        Map<Identifier, Long> produced = new LinkedHashMap<>();
        for (Scenario.Transform transform : run.scenario().transforms()) {
            transform.consume().forEach((item, count) -> {
                Items.add(consumed, item, count);
                Items.add(expected, item, -count);
            });
            transform.produce().forEach((item, count) -> {
                Items.add(produced, item, count);
                Items.add(expected, item, count);
            });
        }
        return new Balance(consumed, produced, expected, Items.counts(run.primaryItems()));
    }

    @Override
    public RuleResult evaluate(RunContext run) {
        Balance balance = balance(run);
        return new RuleResult(NAME, balance.expected().equals(balance.actual()),
                "initial: %s; consume: %s; produce: %s; expected: %s; found: %s".formatted(
                        Items.describe(run.initialCounts()), Items.describe(balance.consumed()),
                        Items.describe(balance.produced()), Items.describe(balance.expected()),
                        Items.describe(balance.actual())));
    }
}
