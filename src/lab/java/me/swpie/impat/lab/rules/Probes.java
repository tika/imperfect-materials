package me.swpie.impat.lab.rules;

import me.swpie.impat.lab.Scenario;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Derives the probe runs of a scenario: one per probe kind for every placed block that has a block entity. */
public final class Probes {
    private Probes() {
    }

    public static List<Scenario> derive(Scenario scenario) {
        List<String> targets = scenario.blocks().entrySet().stream()
                .filter(entry -> hasBlockEntity(entry.getValue()))
                .map(Map.Entry::getKey).toList();
        int at = probeTick(scenario);
        var runs = new ArrayList<Scenario>();
        for (String target : targets) {
            for (String kind : ProbeRule.KINDS) {
                if (scenario.optedOut(kind)) continue;
                String name = scenario.name() + "/" + kind + (targets.size() == 1 ? "" : "-" + target);
                var probe = new Scenario.Probe(kind, target, at, ProbeRule.SETTLE);
                runs.add(ProbeRule.keepsScenario(kind)
                        ? scenario.withProbe(name, Math.max(scenario.maxTicks(), at + ProbeRule.SETTLE + 5), scenario.actions(), scenario.expectations(), null, probe)
                        : scenario.withProbe(name, at + ProbeRule.SETTLE + 5, scenario.actions().stream()
                                .filter(action -> action.at() >= 0 && action.at() < at)
                                .filter(action -> !action.type().equals("save_reload")).toList(), List.of(), null, probe));
            }
        }
        return runs;
    }

    /** {@code probe_at} if set, else five ticks after the last timed action other than save_reload. */
    public static int probeTick(Scenario scenario) {
        if (scenario.probeAt() != null) return scenario.probeAt();
        int last = scenario.actions().stream().filter(action -> action.at() >= 0 && !action.type().equals("save_reload"))
                .mapToInt(Scenario.Action::at).max().orElse(0);
        return last + 5;
    }

    private static boolean hasBlockEntity(Scenario.Placement placement) {
        Block block = BuiltInRegistries.BLOCK.getOptional(placement.block()).orElse(null);
        if (!(block instanceof EntityBlock entityBlock)) return false;
        BlockState state = block.defaultBlockState();
        for (var prop : placement.properties().entrySet()) {
            Property<?> definition = block.getStateDefinition().getProperty(prop.getKey());
            if (definition != null) state = applyProperty(state, definition, prop.getValue());
        }
        return state.hasBlockEntity() && entityBlock.newBlockEntity(BlockPos.ZERO, state) != null;
    }

    private static <T extends Comparable<T>> BlockState applyProperty(BlockState state, Property<T> prop, String value) {
        return prop.getValue(value).map(parsed -> state.setValue(prop, parsed)).orElse(state);
    }
}
