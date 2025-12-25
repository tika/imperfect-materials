package me.swpie.impat.registry;

import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.foundation.item.GradePurity;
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

        if (stack.getItem() instanceof GradedItem gradedItem) {
            MaterialGrade grade = GradeStacks.getGrade(stack);
            event.getToolTip().add(Component.literal("Grade: " + grade));
            event.getToolTip().add(Component.literal("Purity: " + GradePurity.band(grade)));
        }
    }
}
