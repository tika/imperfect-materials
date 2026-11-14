package me.swpie.impat.foundation.loot;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.foundation.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.parameters.LootContextParams;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.LootModifier;

import java.util.Optional;

public final class CopperOreLoot extends LootModifier {
    public static final MapCodec<CopperOreLoot> CODEC = RecordCodecBuilder.mapCodec(
            instance -> codecStart(instance).apply(instance, CopperOreLoot::new));

    private CopperOreLoot(Optional<Holder<LootItemCondition>> condition, int priority) {
        super(condition, priority);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        var state = context.getOptional(LootContextParams.BLOCK_STATE);
        var origin = context.getOptional(LootContextParams.ORIGIN);
        if (state == null || origin == null || !PlacedCopperOre.isCopperOre(state)
                || !(context.getOptional(LootContextParams.THIS_ENTITY) instanceof Player)
                || context.hasParameter(LootContextParams.EXPLOSION_RADIUS)
                || loot.stream().noneMatch(stack -> stack.is(Items.RAW_COPPER))) {
            return loot;
        }

        BlockPos pos = BlockPos.containing(origin);
        var placed = context.getLevel().getChunkAt(pos).getExistingDataOrNull(PlacedCopperOre.POSITIONS.get());
        if (placed != null && placed.contains(pos.asLong())) return loot;

        long seed = context.getLevel().getSeed();
        float mineralogy = OreDeposit.copperMineralogy(seed, pos);
        Item mineral = mineralogy >= 0.86F ? ImperfectMaterials.RAW_NATIVE_COPPER.get()
                : mineralogy >= 0.49F ? ImperfectMaterials.RAW_CHALCOPYRITE.get()
                : ImperfectMaterials.RAW_MALACHITE.get();
        ItemStack sample = new ItemStack(mineral);
        sample.set(ModDataComponents.GRADE.get(), OreDeposit.copperGrade(seed, pos));
        loot.add(sample);
        return loot;
    }

    @Override
    public MapCodec<CopperOreLoot> codec() {
        return CODEC;
    }
}
