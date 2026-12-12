package me.swpie.impat.registry;

import com.mojang.datafixers.util.Either;
import me.swpie.impat.Config;
import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.foundation.ModDataComponents;
import me.swpie.impat.foundation.item.GradeStacks;
import me.swpie.impat.foundation.material.MaterialProfiles;
import me.swpie.impat.foundation.utils.MaterialGrade;
import net.minecraft.client.Minecraft;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderTooltipEvent;

import java.util.List;

/** Tooltips only exist on the client, so this never loads on a dedicated server. */
@EventBusSubscriber(modid = ImperfectMaterials.MODID, value = Dist.CLIENT)
public class ClientEvents {
    @SubscribeEvent
    public static void onGatherTooltipComponents(RenderTooltipEvent.GatherComponents event) {
        ItemStack stack = event.getItemStack();
        boolean gradable = GradeStacks.isGradable(stack);
        MaterialProfiles.Profile profile = MaterialProfiles.of(stack);
        if (!gradable && profile == null) return;

        MaterialGrade grade = null;
        boolean orHigher = false;
        if (gradable) {
            boolean hasExplicitGrade = stack.has(ModDataComponents.GRADE.get());
            if (!hasExplicitGrade && isJeiScreenOpen()) {
                grade = MaterialGrade.D;
                orHigher = true;
            } else {
                grade = GradeStacks.getGrade(stack);
            }
        }

        String formula = (profile != null && Config.TECHNICAL_TOOLTIPS.get()) ? profile.formula() : null;
        var traits = profile != null ? profile.traits() : List.<me.swpie.impat.foundation.material.MaterialTrait>of();
        if (grade == null && formula == null && traits.isEmpty()) return;

        var elements = event.getTooltipElements();
        int insertAt = Math.min(1, elements.size());
        elements.add(insertAt, Either.right(new MaterialProfiles.TooltipData(grade, orHigher, formula, traits)));
    }

    private static boolean isJeiScreenOpen() {
        var screen = Minecraft.getInstance().gui.screen();
        return screen != null && screen.getClass().getName().startsWith("mezz.jei.");
    }
}
