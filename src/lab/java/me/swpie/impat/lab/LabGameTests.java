package me.swpie.impat.lab;

import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.lab.rules.LogCapture;
import me.swpie.impat.lab.rules.ProbeRule;
import me.swpie.impat.lab.rules.Probes;
import me.swpie.impat.lab.rules.Rules;
import me.swpie.impat.lab.selftest.PlantedBugs;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.ArrayList;
import java.util.List;

/**
 * Registers each Lab scenario, and the probe runs derived from it, as a function GameTest in the impmat
 * namespace. Each run gets its own test environment, so runs execute one batch at a time and log lines
 * during a run belong to that run. {@code -Dlab.scenarios=<folder>} picks another scenario folder, as the
 * harness self-tests do.
 */
@Mod(LabGameTests.MOD_ID)
@EventBusSubscriber(modid = LabGameTests.MOD_ID)
public final class LabGameTests {
    static final String MOD_ID = "impmat_lab";
    /** An empty 5x4x3 box; scenarios build what they need. */
    private static final Identifier EMPTY_STRUCTURE = id("lab_empty");
    private static final List<Scenario> SCENARIOS = Scenario.discover(System.getProperty("lab.scenarios", "lab/scenarios"));
    private static List<Scenario> runs;

    public LabGameTests(IEventBus bus) {
        LogCapture.install();
        // Planted-bug blocks belong to headless self-tests; registering them on a live lab engine
        // would break real clients (such as the render node) that do not load impmat_lab.
        if (!Boolean.getBoolean("lab.engine")) {
            PlantedBugs.register(bus);
        }
        for (Scenario scenario : SCENARIOS) {
            for (String name : scenario.optOuts().keySet()) {
                if (!Rules.OPTIONAL.contains(name)) {
                    throw new IllegalArgumentException("Lab scenario " + scenario.name() + " opts out of unknown rule or probe " + name);
                }
            }
            for (String key : scenario.expectFailures().keySet()) {
                int slash = key.indexOf('/');
                if (slash >= 0 && (!ProbeRule.KINDS.contains(key.substring(0, slash)) || scenario.optedOut(key.substring(0, slash)))) {
                    throw new IllegalArgumentException("Lab scenario " + scenario.name() + " expects a failure from probe run "
                            + key.substring(0, slash) + ", which does not run");
                }
            }
        }
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ImperfectMaterials.MODID, path);
    }

    /** The scenarios and their derived probe runs. Needs the block registry, so it is built on first use. */
    private static List<Scenario> runs() {
        if (runs == null) {
            var all = new ArrayList<Scenario>();
            for (Scenario scenario : SCENARIOS) {
                all.add(scenario);
                all.addAll(Probes.derive(scenario));
            }
            runs = List.copyOf(all);
        }
        return runs;
    }

    @SubscribeEvent
    static void registerFunctions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, helper -> {
            for (Scenario run : runs()) {
                helper.register(id(run.name()), test -> ScenarioRunner.run(run, test));
            }
        });
    }

    @SubscribeEvent
    static void registerTests(RegisterGameTestsEvent event) {
        for (Scenario run : runs()) {
            Identifier name = id(run.name());
            var environment = event.registerEnvironment(id("lab/" + run.name()), new TestEnvironmentDefinition.AllOf(List.of()));
            event.registerTest(name, new FunctionGameTestInstance(
                    ResourceKey.create(Registries.TEST_FUNCTION, name),
                    new TestData<>(environment, EMPTY_STRUCTURE, run.maxTicks(), 0, true)));
        }
    }
}
