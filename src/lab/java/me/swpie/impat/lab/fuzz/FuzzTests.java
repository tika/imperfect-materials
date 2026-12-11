package me.swpie.impat.lab.fuzz;

import me.swpie.impat.lab.fuzz.planted.DupeBox;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.FunctionGameTestInstance;
import net.minecraft.gametest.framework.TestData;
import net.minecraft.gametest.framework.TestEnvironmentDefinition;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterGameTestsEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.registries.RegisterEvent;

import java.util.List;

/**
 * Registers the fuzz GameTests, only in fuzz runs ({@code -Dlab.fuzz=true}): {@code impmat:fuzz}, the driver
 * that the run selects with {@code --tests}, and {@code impmat:fuzz_case}, which the driver starts itself once per
 * generated scenario.
 */
@EventBusSubscriber(modid = "impmat_lab")
public final class FuzzTests {
    private static final Identifier DRIVER = Identifier.fromNamespaceAndPath("impmat", "fuzz");
    private static final Identifier CASE = Identifier.fromNamespaceAndPath("impmat", "fuzz_case");
    private static final Identifier STRUCTURE = Identifier.fromNamespaceAndPath("impmat", "lab_empty");
    /** The driver runs until its campaigns end; it finishes the test itself. */
    private static final int DRIVER_TICKS = 50_000_000;
    /** Generated scenarios end by tick {@link Generator#MAX_TICK} + 10; replayed files may run longer. */
    private static final int CASE_TICKS = 2_000;

    private FuzzTests() {
    }

    @SubscribeEvent
    static void registerFunctions(RegisterEvent event) {
        if (!DupeBox.enabled()) return;
        event.register(Registries.TEST_FUNCTION, CASE, () -> Arena::startCase);
        event.register(Registries.TEST_FUNCTION, DRIVER, () -> helper -> FuzzDriver.start(helper,
                helper.getLevel().registryAccess().lookupOrThrow(Registries.TEST_INSTANCE)
                        .getOrThrow(ResourceKey.create(Registries.TEST_INSTANCE, CASE))));
    }

    @SubscribeEvent
    static void registerTests(RegisterGameTestsEvent event) {
        if (!DupeBox.enabled()) return;
        var environment = event.registerEnvironment(Identifier.fromNamespaceAndPath("impmat", "fuzz"),
                new TestEnvironmentDefinition.AllOf(List.of()));
        event.registerTest(DRIVER, new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, DRIVER),
                new TestData<>(environment, STRUCTURE, DRIVER_TICKS, 0, true)));
        event.registerTest(CASE, new FunctionGameTestInstance(ResourceKey.create(Registries.TEST_FUNCTION, CASE),
                new TestData<>(environment, STRUCTURE, CASE_TICKS, 0, true)));
    }

    @SubscribeEvent
    static void afterTick(ServerTickEvent.Post event) {
        FuzzDriver.tick();
    }
}
