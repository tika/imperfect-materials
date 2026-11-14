package me.swpie.impat.foundation.loot;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import me.swpie.impat.ImperfectMaterials;
import net.minecraft.server.level.ServerLevel;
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
public final class PlacedOre {
    private static final MapCodec<Set<Long>> CODEC = Codec.LONG.listOf()
            .<Set<Long>>xmap(HashSet::new, List::copyOf).fieldOf("positions");
    private static final DeferredRegister<AttachmentType<?>> ATTACHMENTS =
            DeferredRegister.create(NeoForgeRegistries.Keys.ATTACHMENT_TYPES, ImperfectMaterials.MODID);
    static final Supplier<AttachmentType<Set<Long>>> POSITIONS = ATTACHMENTS.register("placed_copper_ore",
            () -> AttachmentType.<Set<Long>>builder(() -> new HashSet<>()).serialize(CODEC, set -> !set.isEmpty()).build());

    private PlacedOre() {}

    public static void register(IEventBus bus) {
        ATTACHMENTS.register(bus);
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof ServerLevel level && OreDeposit.typeOf(event.getPlacedBlock()) != null) {
            var chunk = level.getChunkAt(event.getPos());
            if (chunk.getData(POSITIONS).add(event.getPos().asLong())) {
                chunk.markUnsaved();
            }
        }
    }
}
