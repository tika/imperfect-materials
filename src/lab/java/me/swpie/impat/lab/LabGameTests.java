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
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.List;

/** Registers each Lab scenario as a function GameTest in the impmat namespace. */
@EventBusSubscriber(modid = ImperfectMaterials.MODID)
public final class LabGameTests {
    private static final Identifier SCENARIO = id(BloomeryMalachite.NAME);
    /** An empty 5x4x3 box; scenarios build what they need. */
    private static final Identifier EMPTY_STRUCTURE = id("lab_empty");

    private LabGameTests() {
    }

    private static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(ImperfectMaterials.MODID, path);
    }

    @SubscribeEvent
    static void registerFunctions(RegisterEvent event) {
        event.register(Registries.TEST_FUNCTION, SCENARIO, () -> BloomeryMalachite::run);
    }

    @SubscribeEvent
    static void registerTests(RegisterGameTestsEvent event) {
        var environment = event.registerEnvironment(id("lab"), new TestEnvironmentDefinition.AllOf(List.of()));
        event.registerTest(SCENARIO, new FunctionGameTestInstance(
                ResourceKey.create(Registries.TEST_FUNCTION, SCENARIO),
                new TestData<>(environment, EMPTY_STRUCTURE, BloomeryMalachite.MAX_TICKS, 0, true)));
    }
}
