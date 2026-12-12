package me.swpie.impat.registry;

import me.swpie.impat.Config;
import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.foundation.ModDataComponents;
import me.swpie.impat.foundation.item.GradeStacks;
import me.swpie.impat.foundation.utils.MaterialGrade;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.ItemTooltipEvent;

/** Tooltips only exist on the client, so this never loads on a dedicated server. */
@EventBusSubscriber(modid = ImperfectMaterials.MODID, value = Dist.CLIENT)
public class ClientEvents {
    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        ItemStack stack = event.getItemStack();

        if (GradeStacks.isGradable(stack)) {
            boolean hasExplicitGrade = stack.has(ModDataComponents.GRADE.get());
            if (!hasExplicitGrade && isJeiScreenOpen()) {
                event.getToolTip().add(Component.translatable("tooltip.impmat.grade_or_higher",
                        MaterialGrade.D.displayName()).withStyle(ChatFormatting.YELLOW));
            } else {
                MaterialGrade grade = GradeStacks.getGrade(stack);
                event.getToolTip().add(Component.translatable("tooltip.impmat.grade", grade.displayName()));
            }
        }
        if (Config.TECHNICAL_TOOLTIPS.get()) {
            if (stack.is(ImperfectMaterials.RAW_MALACHITE.get())) {
                event.getToolTip().add(Component.translatable("tooltip.impmat.malachite"));
            } else if (stack.is(ImperfectMaterials.RAW_CHALCOPYRITE.get())) {
                event.getToolTip().add(Component.translatable("tooltip.impmat.chalcopyrite"));
            } else if (stack.is(ImperfectMaterials.RAW_NATIVE_COPPER.get())) {
                event.getToolTip().add(Component.translatable("tooltip.impmat.native_copper"));
            } else if (stack.is(ImperfectMaterials.COPPER_INGOT.get()) || stack.is(net.minecraft.world.item.Items.COPPER_INGOT)) {
                event.getToolTip().add(Component.translatable("tooltip.impmat.copper").withStyle(ChatFormatting.GRAY));
            } else if (stack.is(ImperfectMaterials.CURED_RUBBER.get()) || stack.is(ImperfectMaterials.RUBBER_GASKET.get())) {
                event.getToolTip().add(Component.translatable("tooltip.impmat.rubber").withStyle(ChatFormatting.GRAY));
            } else if (stack.is(ImperfectMaterials.ZINC_INGOT.get())) {
                event.getToolTip().add(Component.translatable("tooltip.impmat.zinc").withStyle(ChatFormatting.GRAY));
            } else if (stack.is(ImperfectMaterials.TIN_INGOT.get())) {
                event.getToolTip().add(Component.translatable("tooltip.impmat.tin").withStyle(ChatFormatting.GRAY));
            } else if (stack.is(ImperfectMaterials.BRASS_INGOT.get())) {
                event.getToolTip().add(Component.translatable("tooltip.impmat.brass").withStyle(ChatFormatting.GRAY));
            } else if (stack.is(ImperfectMaterials.BRONZE_INGOT.get())) {
                event.getToolTip().add(Component.translatable("tooltip.impmat.bronze").withStyle(ChatFormatting.GRAY));
            }
        }
    }

    private static boolean isJeiScreenOpen() {
        var screen = Minecraft.getInstance().gui.screen();
        return screen != null && screen.getClass().getName().startsWith("mezz.jei.");
    }
}
