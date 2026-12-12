package me.swpie.impat.integration;

import me.swpie.impat.ImperfectMaterials;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

@JeiPlugin
public final class ImperfectMaterialsJei implements IModPlugin {
    @Override
    public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath(ImperfectMaterials.MODID, "materials");
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        var roasting = Component.translatable("jei.impmat.roasting");
        var bloomery = Component.translatable("jei.impmat.bloomery");
        var hammer = Component.translatable("jei.impmat.hammer");
        var waterwheel = Component.translatable("jei.impmat.waterwheel");
        var rubber = Component.translatable("jei.impmat.rubber");
        var waterPump = Component.translatable("jei.impmat.water_pump");
        var electrical = Component.translatable("jei.impmat.electrical");
        registration.addIngredientInfo(ImperfectMaterials.ROASTING_OVEN_ITEM.get(), roasting);
        registration.addIngredientInfo(ImperfectMaterials.RAW_CHALCOPYRITE.get(), roasting, bloomery);
        registration.addIngredientInfo(ImperfectMaterials.ROASTED_COPPER_DUST.get(), roasting, bloomery);
        registration.addIngredientInfo(ImperfectMaterials.BLOOMERY_ITEM.get(), bloomery);
        registration.addIngredientInfo(ImperfectMaterials.RAW_MALACHITE.get(), bloomery);
        registration.addIngredientInfo(ImperfectMaterials.RAW_NATIVE_COPPER.get(), bloomery);
        registration.addIngredientInfo(ImperfectMaterials.COPPER_BLOOM.get(), bloomery, hammer);
        registration.addIngredientInfo(ImperfectMaterials.TRIP_HAMMER_ITEM.get(), hammer, waterwheel);
        registration.addIngredientInfo(ImperfectMaterials.WATERWHEEL_ITEM.get(), waterwheel, waterPump);
        registration.addIngredientInfo(ImperfectMaterials.COPPER_INGOT.get(), hammer);
        registration.addIngredientInfo(ImperfectMaterials.RUBBER_LOG_ITEM.get(), rubber);
        registration.addIngredientInfo(ImperfectMaterials.RUBBER_SAPLING_ITEM.get(), rubber);
        registration.addIngredientInfo(ImperfectMaterials.LATEX_TAP.get(), rubber);
        registration.addIngredientInfo(ImperfectMaterials.RAW_LATEX.get(), rubber);
        registration.addIngredientInfo(ImperfectMaterials.CURED_RUBBER.get(), rubber, electrical);
        registration.addIngredientInfo(ImperfectMaterials.RUBBER_GASKET.get(), rubber, waterPump);
        registration.addIngredientInfo(ImperfectMaterials.WATER_PUMP_ITEM.get(), waterPump);
        registration.addIngredientInfo(ImperfectMaterials.DYNAMO_ITEM.get(), electrical);
        registration.addIngredientInfo(ImperfectMaterials.COPPER_CABLE_ITEM.get(), electrical);
        registration.addIngredientInfo(ImperfectMaterials.WORKSHOP_LAMP_ITEM.get(), electrical);
    }
}
