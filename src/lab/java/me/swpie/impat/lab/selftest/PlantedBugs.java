package me.swpie.impat.lab.selftest;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/**
 * Deliberately broken blocks for the harness self-tests in lab/scenarios/selftest. They live in the lab source
 * set only, under the impmat_lab namespace, and never reach the mod jar. Each is a one-slot crate:
 * using it with an item puts one in, and using it empty-handed does the bug's action.
 */
public final class PlantedBugs {
    private static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks("impmat_lab");
    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, "impmat_lab");

    static final Map<Bug, DeferredBlock<PlantedCrateBlock>> CRATES = new EnumMap<>(Bug.class);

    static {
        for (Bug bug : Bug.values()) {
            CRATES.put(bug, BLOCKS.registerBlock(bug.id, properties -> new PlantedCrateBlock(properties, bug),
                    properties -> properties.strength(0.5F)
                            .pushReaction(bug == Bug.FRAGILE ? PushReaction.POPPED : PushReaction.IMMOVEABLE)));
        }
    }

    static final DeferredHolder<BlockEntityType<?>, BlockEntityType<PlantedCrateEntity>> CRATE =
            BLOCK_ENTITIES.register("planted_crate", () -> new BlockEntityType<>(PlantedCrateEntity::new,
                    CRATES.values().stream().map(DeferredBlock::get).collect(Collectors.<Block>toUnmodifiableSet())));

    private PlantedBugs() {
    }

    public static void register(IEventBus bus) {
        BLOCKS.register(bus);
        BLOCK_ENTITIES.register(bus);
    }

    /** One planted bug per block. CORRECT is the control: a crate that does everything right. */
    public enum Bug {
        CORRECT("crate"),
        /** Gives the user a diamond out of nothing. Caught by item_conservation. */
        FREE_ITEM("free_item_crate"),
        /** Saves its contents with double the count. Caught by save_reload_consistency. */
        DUPE_ON_SAVE("dupe_on_save_crate"),
        /** Counts uses in its client data but never tells the client. Caught by client_agreement. */
        NO_SYNC("no_sync_crate"),
        /** Logs an error when used. Caught by no_error_log. */
        LOGS_ERROR("error_log_crate"),
        /** Throws when used. Caught by scenario_execution. */
        CRASH("crash_crate"),
        /** Drops its contents twice when removed. Caught by the break and explosion probes. */
        DOUBLE_DROP("double_drop_crate"),
        /** Hands out items without removing them. Caught by the hopper_out probe. */
        LEAKY("leaky_crate"),
        /** Voids whatever is inserted through its container interface. Caught by the hopper_in probe. */
        HUNGRY("hungry_crate"),
        /** Pops when pushed and drops its contents in both the push and the removal. Caught by the piston probe. */
        FRAGILE("fragile_crate"),
        /** Drops a copy of its contents when its chunk unloads. Caught by the chunk_reload probe. */
        UNLOAD_DROP("unload_drop_crate");

        final String id;

        Bug(String id) {
            this.id = id;
        }
    }

    static Set<Bug> all() {
        return CRATES.keySet();
    }
}
