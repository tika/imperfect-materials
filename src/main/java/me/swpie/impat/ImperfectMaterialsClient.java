package me.swpie.impat;

import me.swpie.impat.client.FerrofluidSlimeRenderer;
import me.swpie.impat.client.FieldManualScreen;
import me.swpie.impat.client.MaterialTooltipRenderer;
import me.swpie.impat.client.WaterwheelRenderer;
import me.swpie.impat.client.WorkshopGuideRenderer;
import me.swpie.impat.foundation.fluid.ModFluids;
import me.swpie.impat.foundation.item.FieldManualItem;
import me.swpie.impat.foundation.item.GradeStacks;
import me.swpie.impat.foundation.material.MaterialProfiles;
import me.swpie.impat.foundation.utils.MaterialGrade;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.block.FluidModel;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.resources.Identifier;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.RegisterClientTooltipComponentFactoriesEvent;
import net.neoforged.neoforge.client.event.RegisterFluidModelsEvent;
import net.neoforged.neoforge.client.event.RegisterItemDecorationsEvent;
import net.neoforged.neoforge.client.gui.ConfigurationScreen;
import net.neoforged.neoforge.client.gui.IConfigScreenFactory;
import net.neoforged.neoforge.common.NeoForge;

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
        NeoForge.EVENT_BUS.addListener(WorkshopGuideRenderer::onExtractOutline);
        FieldManualItem.setClientOpener(player -> FieldManualScreen.open());
    }

    @SubscribeEvent
    static void registerItemDecorations(RegisterItemDecorationsEvent event) {
        net.neoforged.neoforge.client.IItemDecorator gradeBadge = (graphics, font, stack, x, y) -> {
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.screen == null || !minecraft.hasShiftDown()) {
                return false;
            }
            MaterialGrade grade = GradeStacks.getGrade(stack);
            graphics.pose().pushMatrix();
            graphics.pose().translate(x, y + 10);
            graphics.pose().scale(0.625F, 0.625F);
            graphics.text(font, grade.badge(), 0, 0, grade.color());
            graphics.pose().popMatrix();
            return false;
        };
        event.register(ImperfectMaterials.COPPER_INGOT.get(), gradeBadge);
        event.register(ImperfectMaterials.TIN_INGOT.get(), gradeBadge);
        event.register(ImperfectMaterials.ZINC_INGOT.get(), gradeBadge);
        event.register(ImperfectMaterials.LEAD_INGOT.get(), gradeBadge);
        event.register(ImperfectMaterials.SILVER_INGOT.get(), gradeBadge);
        event.register(ImperfectMaterials.BRONZE_INGOT.get(), gradeBadge);
        event.register(ImperfectMaterials.BRASS_INGOT.get(), gradeBadge);
        event.register(net.minecraft.world.item.Items.IRON_INGOT, gradeBadge);
        event.register(net.minecraft.world.item.Items.COPPER_INGOT, gradeBadge);
        event.register(net.minecraft.world.item.Items.GOLD_INGOT, gradeBadge);
    }

    @SubscribeEvent
    static void registerTooltipComponents(RegisterClientTooltipComponentFactoriesEvent event) {
        event.register(MaterialProfiles.TooltipData.class, MaterialTooltipRenderer::new);
    }

    @SubscribeEvent
    static void registerRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(ImperfectMaterials.WATERWHEEL_ENTITY.get(), WaterwheelRenderer::new);
        event.registerEntityRenderer(ImperfectMaterials.FERROFLUID_SLIME.get(), FerrofluidSlimeRenderer::new);
    }

    @SubscribeEvent
    static void registerFluidModels(RegisterFluidModelsEvent event) {
        Material still = new Material(Identifier.withDefaultNamespace("block/water_still"), true);
        Material flow = new Material(Identifier.withDefaultNamespace("block/water_flow"), true);
        event.register(new FluidModel.Unbaked(still, flow, null, state -> 0xFF1F1D24),
                ModFluids.CRUDE_OIL, ModFluids.CRUDE_OIL_FLOWING);
        event.register(new FluidModel.Unbaked(still, flow, null, state -> 0xFFE6C85A),
                ModFluids.NAPHTHA, ModFluids.NAPHTHA_FLOWING);
        event.register(new FluidModel.Unbaked(still, flow, null, state -> 0xFFE0B832),
                ModFluids.SULFURIC_ACID_FLUID, ModFluids.SULFURIC_ACID_FLOWING);
        event.register(new FluidModel.Unbaked(still, flow, null, state -> 0xFFF0E9D8),
                ModFluids.LIQUID_LATEX, ModFluids.LIQUID_LATEX_FLOWING);
    }

    @SubscribeEvent
    static void onClientSetup(FMLClientSetupEvent event) {
    }
}
