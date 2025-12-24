package me.swpie.impat.foundation.item;

import me.swpie.impat.foundation.utils.MaterialGrade;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.NotNull;

// Definition for any material that should be graded, providing correct overrides
public class GradedItem extends Item {
    private final MaterialGrade grade;

    public GradedItem(Properties properties, MaterialGrade grade) {
        super(properties);
        this.grade = grade;
    }

    // Auto-glint for S-tier
    @Override
    public boolean isFoil(@NotNull ItemStack stack) {
        return this.grade == MaterialGrade.S || super.isFoil(stack);
    }

    public MaterialGrade getGrade() {
        return grade;
    }
}
