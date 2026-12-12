package me.swpie.impat.foundation.item;

import me.swpie.impat.foundation.ModDataComponents;
import me.swpie.impat.foundation.utils.MaterialGrade;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomModelData;

import java.util.List;

public final class GradeStacks {
    private GradeStacks() {}

    public static boolean isGradable(ItemStack stack) {
        return stack.getItem() instanceof GradedItem
                || stack.is(Items.IRON_INGOT)
                || stack.is(Items.COPPER_INGOT)
                || stack.is(Items.GOLD_INGOT);
    }

    public static void setGrade(ItemStack stack, MaterialGrade grade) {
        stack.set(ModDataComponents.GRADE.get(), grade);

        // Keep the legacy model data on graded stacks for saved-stack compatibility.
        stack.set(DataComponents.CUSTOM_MODEL_DATA,
                new CustomModelData(
                        List.of((float) grade.modelIndex()),
                        List.of(), List.of(), List.of()
                ));
    }

    public static MaterialGrade getGrade(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.GRADE.get(), MaterialGrade.D);
    }
}
