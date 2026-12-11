package me.swpie.impat.lab;

import me.swpie.impat.ImperfectMaterials;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.List;

/** Registers each Lab scenario as a function GameTest in the impmat namespace. */
@Mod(LabGameTests.MOD_ID)
@EventBusSubscriber(modid = LabGameTests.MOD_ID)
public final class LabGameTests {
    static final String MOD_ID = "impmat_lab";
    /** An empty 5x4x3 box; scenarios build what they need. */
    private static final Identifier EMPTY_STRUCTURE = id("lab_empty");
    private static final List<Scenario> SCENARIOS = Scenario.discover();

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ImperfectMaterials.MODID, path);
    }

    @SubscribeEvent
    static void registerFunctions(RegisterEvent event) {
        for (Scenario scenario : SCENARIOS) {
            event.register(Registries.TEST_FUNCTION, id(scenario.name()),
                    () -> helper -> ScenarioRunner.run(scenario, helper));
        }
    }

    @SubscribeEvent
    static void registerTests(RegisterGameTestsEvent event) {
        if (SCENARIOS.isEmpty()) return;
        var environment = event.registerEnvironment(id("lab"), new TestEnvironmentDefinition.AllOf(List.of()));
        for (Scenario scenario : SCENARIOS) {
            Identifier name = id(scenario.name());
            event.registerTest(name, new FunctionGameTestInstance(
                    ResourceKey.create(Registries.TEST_FUNCTION, name),
                    new TestData<>(environment, EMPTY_STRUCTURE, scenario.maxTicks(), 0, true)));
        }
    }
}
