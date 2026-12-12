package me.swpie.impat.foundation.loot;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import me.swpie.impat.ImperfectMaterials;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.neoforged.neoforge.common.loot.LootModifier;

/**
 * Adds lore-appropriate Age 0-1 minerals and workshop items into vanilla dungeon, mineshaft,
 * temple, and village blacksmith chests so exploration feeds directly into your workshop.
 */
public final class WorkshopChestLoot extends LootModifier {
    public static final MapCodec<WorkshopChestLoot> CODEC = RecordCodecBuilder.mapCodec(
            instance -> codecStart(instance).apply(instance, WorkshopChestLoot::new));

    private WorkshopChestLoot(LootItemCondition[] conditions, int priority) {
        super(conditions, priority);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(ObjectArrayList<ItemStack> loot, LootContext context) {
        String id = context.getQueriedLootTableId().toString();
        if (!id.startsWith("minecraft:chests/")) return loot;

        boolean mineshaft = id.contains("abandoned_mineshaft");
        boolean smith = id.contains("village_weaponsmith") || id.contains("village_toolsmith") || id.contains("village_armorer");
        boolean temple = id.contains("jungle_temple") || id.contains("desert_pyramid") || id.contains("shipwreck_treasure");
        if (!mineshaft && !smith && !temple) return loot;

        var rand = context.getRandom();
        if (mineshaft) {
            if (rand.nextFloat() < 0.55F) add(loot, ImperfectMaterials.RAW_MALACHITE.get(), 1 + rand.nextInt(3));
            if (rand.nextFloat() < 0.45F) add(loot, ImperfectMaterials.RAW_TIN.get(), 1 + rand.nextInt(2));
            if (rand.nextFloat() < 0.40F) add(loot, ImperfectMaterials.RAW_GALENA.get(), 1 + rand.nextInt(2));
            if (rand.nextFloat() < 0.35F) add(loot, ImperfectMaterials.SULFUR.get(), 1 + rand.nextInt(2));
        } else if (smith) {
            if (rand.nextFloat() < 0.50F) add(loot, ImperfectMaterials.CLAY_CRUCIBLE.get(), 1);
            if (rand.nextFloat() < 0.35F) add(loot, ImperfectMaterials.FIREBRICK.get(), 1 + rand.nextInt(2));
            if (rand.nextFloat() < 0.25F) add(loot, ImperfectMaterials.PYROMETER.get(), 1);
        } else if (temple) {
            if (rand.nextFloat() < 0.50F) add(loot, ImperfectMaterials.LATEX_TAP.get(), 1);
            if (rand.nextFloat() < 0.45F) add(loot, ImperfectMaterials.CRYSTAL_SEED.get(), 1 + rand.nextInt(2));
            if (rand.nextFloat() < 0.40F) add(loot, ImperfectMaterials.RAW_BITUMEN.get(), 1 + rand.nextInt(3));
        }
        return loot;
    }

    private static void add(ObjectArrayList<ItemStack> loot, Item item, int count) {
        loot.add(new ItemStack(item, count));
    }

    @Override
    public MapCodec<WorkshopChestLoot> codec() {
        return CODEC;
    }
}
