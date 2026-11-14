package me.swpie.impat.foundation.item;

import me.swpie.impat.foundation.ModDataComponents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jspecify.annotations.Nullable;

public final class CopperMineralItem extends Item {
    public CopperMineralItem(Properties properties) {
        super(properties);
    }

    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity owner, @Nullable EquipmentSlot slot) {
        // Samples made by the old loot modifier can stack with new samples after inventory pickup.
        stack.remove(ModDataComponents.GRADE.get());
    }
}
