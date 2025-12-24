package me.swpie.impat.foundation.item;

import me.swpie.impat.foundation.utils.MaterialGrade;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

// Definition for any material that should be graded, providing correct overrides
public class GradedItem extends Item {
    public GradedItem(Item.Properties properties) {
        super(properties);
    }
}
