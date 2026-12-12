package me.swpie.impat.integration;

import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.foundation.fluid.ModFluids;
import me.swpie.impat.foundation.item.GradeStacks;
import me.swpie.impat.foundation.utils.MaterialGrade;
import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.widgets.IRecipeExtrasBuilder;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.types.IRecipeType;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ItemLike;

import java.util.List;

@JeiPlugin
public final class ImperfectMaterialsJei implements IModPlugin {
    public record ProcessRecipe(List<ItemStack> primary, List<ItemStack> catalyst, ItemStack output,
                                int arrowTicks, String noteKey) {}

    private static final IRecipeType<ProcessRecipe> ROASTING =
            IRecipeType.create(ImperfectMaterials.MODID, "roasting", ProcessRecipe.class);
    private static final IRecipeType<ProcessRecipe> BLOOMERY =
            IRecipeType.create(ImperfectMaterials.MODID, "bloomery", ProcessRecipe.class);
    private static final IRecipeType<ProcessRecipe> FORGING =
            IRecipeType.create(ImperfectMaterials.MODID, "forging", ProcessRecipe.class);
    private static final IRecipeType<ProcessRecipe> TAPPING =
            IRecipeType.create(ImperfectMaterials.MODID, "tapping", ProcessRecipe.class);
    private static final IRecipeType<ProcessRecipe> CRUCIBLE =
            IRecipeType.create(ImperfectMaterials.MODID, "crucible", ProcessRecipe.class);
    private static final IRecipeType<ProcessRecipe> CASTING =
            IRecipeType.create(ImperfectMaterials.MODID, "casting", ProcessRecipe.class);
    private static final IRecipeType<ProcessRecipe> CRYSTALLIZING =
            IRecipeType.create(ImperfectMaterials.MODID, "crystallizing", ProcessRecipe.class);
    private static final IRecipeType<ProcessRecipe> CVD =
            IRecipeType.create(ImperfectMaterials.MODID, "cvd", ProcessRecipe.class);

    @Override
    public Identifier getPluginUid() {
        return Identifier.fromNamespaceAndPath(ImperfectMaterials.MODID, "materials");
    }

    @Override
    public void registerCategories(IRecipeCategoryRegistration registration) {
        IGuiHelper gui = registration.getJeiHelpers().getGuiHelper();
        registration.addRecipeCategories(
                new ProcessCategory(ROASTING, "jei.impmat.category.roasting", ImperfectMaterials.ROASTING_OVEN_ITEM.get(), gui),
                new ProcessCategory(BLOOMERY, "jei.impmat.category.bloomery", ImperfectMaterials.BLOOMERY_ITEM.get(), gui),
                new ProcessCategory(FORGING, "jei.impmat.category.forging", ImperfectMaterials.TRIP_HAMMER_ITEM.get(), gui),
                new ProcessCategory(TAPPING, "jei.impmat.category.tapping", ImperfectMaterials.LATEX_TAP.get(), gui),
                new ProcessCategory(CRUCIBLE, "jei.impmat.category.crucible", ImperfectMaterials.ALLOY_CRUCIBLE_ITEM.get(), gui),
                new ProcessCategory(CASTING, "jei.impmat.category.casting", ImperfectMaterials.CASTING_BASIN_ITEM.get(), gui),
                new ProcessCategory(CRYSTALLIZING, "jei.impmat.category.crystallizing", ImperfectMaterials.CRYSTALLIZING_DISH_ITEM.get(), gui),
                new ProcessCategory(CVD, "jei.impmat.category.cvd", ImperfectMaterials.CVD_CHAMBER_ITEM.get(), gui)
        );
    }

    @Override
    public void registerRecipeCatalysts(IRecipeCatalystRegistration registration) {
        registration.addCraftingStation(ROASTING, ImperfectMaterials.ROASTING_OVEN_ITEM.get());
        registration.addCraftingStation(BLOOMERY, ImperfectMaterials.BLOOMERY_ITEM.get());
        registration.addCraftingStation(FORGING,
                ImperfectMaterials.TRIP_HAMMER_ITEM.get(), Items.CAMPFIRE, ImperfectMaterials.WATERWHEEL_ITEM.get());
        registration.addCraftingStation(TAPPING,
                ImperfectMaterials.LATEX_TAP.get(), ImperfectMaterials.RUBBER_LOG_ITEM.get());
        registration.addCraftingStation(CRUCIBLE, ImperfectMaterials.ALLOY_CRUCIBLE_ITEM.get());
        registration.addCraftingStation(CASTING, ImperfectMaterials.CASTING_BASIN_ITEM.get());
        registration.addCraftingStation(CRYSTALLIZING, ImperfectMaterials.CRYSTALLIZING_DISH_ITEM.get());
        registration.addCraftingStation(CVD, ImperfectMaterials.CVD_CHAMBER_ITEM.get());
    }

    @Override
    public void registerRecipes(IRecipeRegistration registration) {
        ItemStack charcoal = new ItemStack(Items.CHARCOAL);
        ItemStack coal = new ItemStack(Items.COAL);
        ItemStack bloom = new ItemStack(ImperfectMaterials.COPPER_BLOOM.get());
        ItemStack copperIngot = new ItemStack(ImperfectMaterials.COPPER_INGOT.get());
        GradeStacks.setGrade(copperIngot, MaterialGrade.B);

        registration.addRecipes(ROASTING, List.of(
                new ProcessRecipe(
                        List.of(new ItemStack(ImperfectMaterials.RAW_CHALCOPYRITE.get())),
                        List.of(charcoal, coal),
                        new ItemStack(ImperfectMaterials.ROASTED_COPPER_DUST.get()),
                        200, "jei.impmat.note.roast_sulfur")
        ));

        registration.addRecipes(BLOOMERY, List.of(
                new ProcessRecipe(
                        List.of(new ItemStack(ImperfectMaterials.RAW_MALACHITE.get())),
                        List.of(charcoal), bloom, 200, "jei.impmat.note.bellows"),
                new ProcessRecipe(
                        List.of(new ItemStack(ImperfectMaterials.RAW_NATIVE_COPPER.get())),
                        List.of(charcoal), bloom, 200, "jei.impmat.note.bellows"),
                new ProcessRecipe(
                        List.of(new ItemStack(ImperfectMaterials.ROASTED_COPPER_DUST.get())),
                        List.of(charcoal), bloom, 200, "jei.impmat.note.bellows"),
                new ProcessRecipe(
                        List.of(new ItemStack(ImperfectMaterials.RAW_CHALCOPYRITE.get())),
                        List.of(charcoal), bloom, 200, "jei.impmat.note.direct_sulfide")
        ));

        registration.addRecipes(FORGING, List.of(
                new ProcessRecipe(
                        List.of(bloom),
                        List.of(new ItemStack(Items.CAMPFIRE)),
                        copperIngot, 80, "jei.impmat.note.forging")
        ));

        registration.addRecipes(TAPPING, List.of(
                new ProcessRecipe(
                        List.of(new ItemStack(ImperfectMaterials.RUBBER_LOG_ITEM.get())),
                        List.of(new ItemStack(ImperfectMaterials.LATEX_TAP.get())),
                        new ItemStack(ImperfectMaterials.RAW_LATEX.get()),
                        90, "jei.impmat.note.tapping")
        ));

        ItemStack bronzeOut = new ItemStack(ImperfectMaterials.BRONZE_INGOT.get(), 4);
        GradeStacks.setGrade(bronzeOut, MaterialGrade.B);
        ItemStack brassOut = new ItemStack(ImperfectMaterials.BRASS_INGOT.get(), 4);
        GradeStacks.setGrade(brassOut, MaterialGrade.B);
        ItemStack threeCopper = new ItemStack(ImperfectMaterials.COPPER_INGOT.get(), 3);
        GradeStacks.setGrade(threeCopper, MaterialGrade.B);

        registration.addRecipes(CRUCIBLE, List.of(
                new ProcessRecipe(
                        List.of(threeCopper),
                        List.of(new ItemStack(ImperfectMaterials.TIN_INGOT.get())),
                        bronzeOut, 160, "jei.impmat.note.crucible_bronze"),
                new ProcessRecipe(
                        List.of(threeCopper),
                        List.of(new ItemStack(ImperfectMaterials.ZINC_INGOT.get())),
                        brassOut, 160, "jei.impmat.note.crucible_brass"),
                new ProcessRecipe(
                        List.of(new ItemStack(ImperfectMaterials.RAW_LATEX.get())),
                        List.of(new ItemStack(ImperfectMaterials.SULFUR.get())),
                        new ItemStack(ImperfectMaterials.CURED_RUBBER.get(), 2),
                        60, "jei.impmat.note.crucible_vulcanize")
        ));

        registration.addRecipes(CASTING, List.of(
                new ProcessRecipe(
                        List.of(new ItemStack(ImperfectMaterials.BRONZE_INGOT.get(), 2)),
                        List.of(new ItemStack(ImperfectMaterials.PICKAXE_MOLD.get())),
                        new ItemStack(ImperfectMaterials.BRONZE_PICKAXE_HEAD.get()),
                        40, "jei.impmat.note.casting"),
                new ProcessRecipe(
                        List.of(new ItemStack(ImperfectMaterials.BRASS_INGOT.get(), 2)),
                        List.of(new ItemStack(ImperfectMaterials.PICKAXE_MOLD.get())),
                        new ItemStack(ImperfectMaterials.BRASS_PICKAXE_HEAD.get()),
                        40, "jei.impmat.note.casting"),
                new ProcessRecipe(
                        List.of(new ItemStack(ImperfectMaterials.SILVER_INGOT.get(), 2)),
                        List.of(new ItemStack(ImperfectMaterials.PICKAXE_MOLD.get())),
                        new ItemStack(ImperfectMaterials.SILVER_PICKAXE_HEAD.get()),
                        40, "jei.impmat.note.casting")
        ));

        ItemStack refinedCu = new ItemStack(ImperfectMaterials.COPPER_INGOT.get(), 1);
        GradeStacks.setGrade(refinedCu, MaterialGrade.A);
        registration.addRecipes(CRYSTALLIZING, List.of(
                new ProcessRecipe(
                        List.of(new ItemStack(ImperfectMaterials.CRYSTAL_SEED.get())),
                        List.of(new ItemStack(ImperfectMaterials.SULFURIC_ACID.get())),
                        new ItemStack(ImperfectMaterials.CRYSTAL_SEED.get(), 3),
                        80, "jei.impmat.note.crystallizing"),
                new ProcessRecipe(
                        List.of(new ItemStack(ImperfectMaterials.ROASTED_COPPER_DUST.get())),
                        List.of(new ItemStack(ImperfectMaterials.SULFURIC_ACID.get())),
                        refinedCu, 80, "jei.impmat.note.crystallizing")
        ));

        registration.addRecipes(CVD, List.of(
                new ProcessRecipe(
                        List.of(new ItemStack(ImperfectMaterials.COAL_COKE.get())),
                        List.of(new ItemStack(ModFluids.NAPHTHA_BUCKET.get()), new ItemStack(ImperfectMaterials.HYDROGEN_BOTTLE.get())),
                        new ItemStack(ImperfectMaterials.GRAPHENE_SHEET.get(), 2),
                        80, "jei.impmat.note.cvd"),
                new ProcessRecipe(
                        List.of(new ItemStack(ImperfectMaterials.CRYSTAL_SEED.get())),
                        List.of(new ItemStack(ModFluids.NAPHTHA_BUCKET.get()), new ItemStack(ImperfectMaterials.HYDROGEN_BOTTLE.get())),
                        new ItemStack(Items.DIAMOND),
                        80, "jei.impmat.note.cvd")
        ));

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

    private static final class ProcessCategory implements IRecipeCategory<ProcessRecipe> {
        private final IRecipeType<ProcessRecipe> type;
        private final Component title;
        private final IDrawable icon;

        ProcessCategory(IRecipeType<ProcessRecipe> type, String titleKey, ItemLike iconItem, IGuiHelper gui) {
            this.type = type;
            this.title = Component.translatable(titleKey);
            this.icon = gui.createDrawableItemLike(iconItem);
        }

        @Override
        public IRecipeType<ProcessRecipe> getRecipeType() {
            return type;
        }

        @Override
        public Component getTitle() {
            return title;
        }

        @Override
        public int getWidth() {
            return 146;
        }

        @Override
        public int getHeight() {
            return 44;
        }

        @Override
        public IDrawable getIcon() {
            return icon;
        }

        @Override
        public void setRecipe(IRecipeLayoutBuilder builder, ProcessRecipe recipe, IFocusGroup focuses) {
            builder.addInputSlot(8, 6)
                    .setStandardSlotBackground()
                    .addItemStacks(recipe.primary());
            builder.addInputSlot(34, 6)
                    .setStandardSlotBackground()
                    .addItemStacks(recipe.catalyst());
            builder.addOutputSlot(114, 6)
                    .setOutputSlotBackground()
                    .addItemStacks(List.of(recipe.output()));
        }

        @Override
        public void createRecipeExtras(IRecipeExtrasBuilder builder, ProcessRecipe recipe, IFocusGroup focuses) {
            builder.addAnimatedRecipeArrowWidget(recipe.arrowTicks())
                    .setPosition(68, 7);
            builder.addText(Component.translatable(recipe.noteKey()), getWidth() - 8, 12)
                    .setPosition(4, 30)
                    .setColor(0xFF555555);
        }
    }
}
