package me.swpie.impat.registry;

import me.swpie.impat.Config;
import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.foundation.ModDataComponents;
import me.swpie.impat.foundation.item.GradeStacks;
import me.swpie.impat.foundation.item.GradedItem;
import me.swpie.impat.foundation.utils.MaterialGrade;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;

import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

@EventBusSubscriber(modid = ImperfectMaterials.MODID)
public class ClientEvents {
    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();

        if (stack.getItem() instanceof GradedItem) {
            MaterialGrade grade = GradeStacks.getGrade(stack);
            event.getToolTip().add(Component.translatable("tooltip.impmat.grade", grade.name()));
        } else if (stack.is(ImperfectMaterials.COPPER_BLOOM.get())) {
            Float purity = stack.get(ModDataComponents.PURITY.get());
            event.getToolTip().add(purity == null
                    ? Component.translatable("tooltip.impmat.grade_unassayed")
                    : Component.translatable("tooltip.impmat.grade", MaterialGrade.fromPurity(purity).name()));
        } else if (Config.TECHNICAL_TOOLTIPS.get()) {
            if (stack.is(ImperfectMaterials.RAW_MALACHITE.get())) {
                event.getToolTip().add(Component.translatable("tooltip.impmat.malachite"));
            } else if (stack.is(ImperfectMaterials.RAW_CHALCOPYRITE.get())) {
                event.getToolTip().add(Component.translatable("tooltip.impmat.chalcopyrite"));
            } else if (stack.is(ImperfectMaterials.RAW_NATIVE_COPPER.get())) {
                event.getToolTip().add(Component.translatable("tooltip.impmat.native_copper"));
            }
        }
    }
}
