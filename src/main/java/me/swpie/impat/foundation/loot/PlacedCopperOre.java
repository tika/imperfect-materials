package me.swpie.impat.foundation.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import me.swpie.impat.ImperfectMaterials;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.attachment.AttachmentType;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

@EventBusSubscriber(modid = ImperfectMaterials.MODID)
public final class PlacedCopperOre {
    private static final MapCodec<Set<Long>> CODEC = Codec.LONG.listOf()
            .<Set<Long>>xmap(HashSet::new, List::copyOf).fieldOf("positions");
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, ImperfectMaterials.MODID);
    static final Supplier<AttachmentType<Set<Long>>> POSITIONS = ATTACHMENTS.register("placed_copper_ore",
            () -> AttachmentType.<Set<Long>>builder(() -> new HashSet<>()).serialize(CODEC, set -> !set.isEmpty()).build());

    private PlacedCopperOre() {}

    public static void register(IEventBus bus) {
        ATTACHMENTS.register(bus);
    }

    static boolean isCopperOre(BlockState state) {
        return state.is(Blocks.COPPER_ORE) || state.is(Blocks.DEEPSLATE_COPPER_ORE);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof ServerLevel level && isCopperOre(event.getPlacedBlock())) {
            var chunk = level.getChunkAt(event.getPos());
            if (chunk.getData(POSITIONS).add(event.getPos().asLong())) {
                chunk.markUnsaved();
            }
        }
    }
}
