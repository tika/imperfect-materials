package me.swpie.impat.foundation.item;

import me.swpie.impat.foundation.ModDataComponents;
import me.swpie.impat.foundation.utils.MaterialGrade;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomModelData;

import java.util.List;

public final class GradeStacks {
    private GradeStacks() {}

    public static void setGrade(ItemStack stack, MaterialGrade grade) {
        stack.set(ModDataComponents.GRADE.get(), grade);

        // Renders correctly
        stack.set(DataComponents.CUSTOM_MODEL_DATA,
                new CustomModelData(
                        List.of((float) grade.modelIndex()),
                        List.of(), List.of(), List.of()
                ));
    }

    private static CustomModelData customModelDataFor(MaterialGrade grade) {
        // 1.21.4+ style: lists (floats/flags/strings/colors) :contentReference[oaicite:4]{index=4}
        return new CustomModelData(
                List.of((float) grade.modelIndex()), // floats[0] = 0..4
                List.of(),                            // flags
                List.of(),                            // strings
                List.of()                             // colors
        );

        // If your version uses the old int-based CMD constructor, the compiler will complain.
        // Then replace with: return new CustomModelData(grade.modelIndex());
    }

    public static MaterialGrade getGrade(ItemStack stack) {
        return stack.getOrDefault(ModDataComponents.GRADE.get(), MaterialGrade.D);
    }
}
