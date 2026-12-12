package me.swpie.impat.foundation.loot;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import me.swpie.impat.ImperfectMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.LootModifier;

import java.util.Optional;

public final class OrePocketLoot extends LootModifier {
    public static final MapCodec<OrePocketLoot> CODEC = RecordCodecBuilder.mapCodec(
            instance -> codecStart(instance).apply(instance, OrePocketLoot::new));

    private OrePocketLoot(LootItemCondition[] conditions, int priority) {
        super(conditions, priority);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        var state = context.getOptionalParameter(LootContextParams.BLOCK_STATE);
        var origin = context.getOptionalParameter(LootContextParams.ORIGIN);
        var type = state == null ? null : OreDeposit.typeOf(state);
        if (type == null || origin == null
                || !(context.getOptionalParameter(LootContextParams.THIS_ENTITY) instanceof Player)
                || context.hasParameter(LootContextParams.EXPLOSION_RADIUS)
                || loot.stream().noneMatch(stack -> stack.is(type.raw()))) {
            return loot;
        }

        BlockPos pos = BlockPos.containing(origin);
        var placed = context.getLevel().getChunkAt(pos).getExistingDataOrNull(PlacedOre.POSITIONS.get());
        if (placed != null && placed.contains(pos.asLong())) return loot;

        boolean rich = type.isRich(pos);
        if (type != OreDeposit.Type.COPPER) {
            if (rich) loot.add(new ItemStack(type.raw()));
            return loot;
        }

        long seed = context.getLevel().getSeed();
        float mineralogy = OreDeposit.copperMineralogy(seed, pos);
        Item mineral = mineralogy >= 0.86F ? ImperfectMaterials.RAW_NATIVE_COPPER.get()
                : mineralogy >= 0.49F ? ImperfectMaterials.RAW_CHALCOPYRITE.get()
                : ImperfectMaterials.RAW_MALACHITE.get();
        loot.add(new ItemStack(mineral, rich ? 2 : 1));
        return loot;
    }

    @Override
    public MapCodec<OrePocketLoot> codec() {
        return CODEC;
    }
}
