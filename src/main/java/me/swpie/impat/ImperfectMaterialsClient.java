package me.swpie.impat;

import me.swpie.impat.foundation.ModDataComponents;
import me.swpie.impat.foundation.item.GradeStacks;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.IItemDecorator;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;

// This class will not load on dedicated servers. Accessing client side code from here is safe.
@Mod(value = ImperfectMaterials.MODID, dist = Dist.CLIENT)
// You can use EventBusSubscriber to automatically register all static methods in the class annotated with @SubscribeEvent
@EventBusSubscriber(modid = ImperfectMaterials.MODID, value = Dist.CLIENT)
public class ImperfectMaterialsClient {
    public ImperfectMaterialsClient(ModContainer container) {
        // Allows NeoForge to create a config screen for this mod's configs.
        // The config screen is accessed by going to the Mods screen > clicking on your mod > clicking on config.
        // Do not forget to add translations for your config options to the en_us.json file.
        container.registerExtensionPoint(IConfigScreenFactory.class, ConfigurationScreen::new);
    }

    @SubscribeEvent
    static void registerItemDecorations(RegisterItemDecorationsEvent event) {
        IItemDecorator gradeDecorator = (graphics, font, stack, x, y) -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.gui.screen() == null || !minecraft.hasShiftDown()
                    || (!stack.is(ImperfectMaterials.COPPER_INGOT.get()) && !stack.has(ModDataComponents.GRADE.get()))) {
                return false;
            }

            // Fit the grade to the left of the vanilla stack count.
            graphics.pose().pushMatrix();
            graphics.pose().translate(x, y + 10);
            graphics.pose().scale(0.625F, 0.625F);
            graphics.text(font, GradeStacks.getGrade(stack).name(), 0, 0, 0xFFFFFFFF);
            graphics.pose().popMatrix();
            return false;
        };
        event.register(ImperfectMaterials.COPPER_INGOT.get(), gradeDecorator);
        event.register(ImperfectMaterials.RAW_MALACHITE.get(), gradeDecorator);
        event.register(ImperfectMaterials.RAW_CHALCOPYRITE.get(), gradeDecorator);
        event.register(ImperfectMaterials.RAW_NATIVE_COPPER.get(), gradeDecorator);
    }

    @SubscribeEvent
    static void onClientSetup(FMLClientSetupEvent event) {
        // Some client setup code
        ImperfectMaterials.LOGGER.info("HELLO FROM CLIENT SETUP");
        ImperfectMaterials.LOGGER.info("MINECRAFT NAME >> {}", Minecraft.getInstance().getUser().getName());
    }
}
