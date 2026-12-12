package me.swpie.impat.foundation.fluid;

import me.swpie.impat.ImperfectMaterials;
import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.BucketItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.FlowingFluid;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.SoundActions;
import net.neoforged.neoforge.fluids.BaseFlowingFluid;
import net.neoforged.neoforge.fluids.FluidType;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

/**
 * Real flowable, bucketable, tank-storable NeoForge liquids:
 * Crude Oil, Liquid Naphtha (EXU2-inspired distillate), Sulfuric Acid, and Liquid Latex.
 */
public final class ModFluids {
    public static final DeferredRegister<FluidType> FLUID_TYPES =
            DeferredRegister.create(NeoForgeRegistries.Keys.FLUID_TYPES, ImperfectMaterials.MODID);
    public static final DeferredRegister<Fluid> FLUIDS =
            DeferredRegister.create(Registries.FLUID, ImperfectMaterials.MODID);

    // 1. Crude Oil (thick, dark viscous hydrocarbon)
    public static final DeferredHolder<FluidType, FluidType> CRUDE_OIL_TYPE = FLUID_TYPES.register("crude_oil",
            () -> new FluidType(FluidType.Properties.create()
                    .density(920).viscosity(3200).temperature(300)
                    .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL_LAVA)
                    .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY_LAVA)));
    public static final DeferredHolder<Fluid, FlowingFluid> CRUDE_OIL =
            FLUIDS.register("crude_oil", () -> new BaseFlowingFluid.Source(crudeOilProps()));
    public static final DeferredHolder<Fluid, FlowingFluid> CRUDE_OIL_FLOWING =
            FLUIDS.register("crude_oil_flowing", () -> new BaseFlowingFluid.Flowing(crudeOilProps()));
    public static final DeferredBlock<LiquidBlock> CRUDE_OIL_BLOCK = ImperfectMaterials.BLOCKS.registerBlock(
            "crude_oil_block", props -> new LiquidBlock(CRUDE_OIL.get(), props),
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).replaceable().noCollision()
                    .strength(100.0F).pushReaction(PushReaction.DESTROY).noLootTable().liquid());
    public static final DeferredItem<BucketItem> CRUDE_OIL_BUCKET = ImperfectMaterials.ITEMS.registerItem(
            "crude_oil_bucket", props -> new BucketItem(CRUDE_OIL.get(), props),
            () -> new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1));

    private static BaseFlowingFluid.Properties crudeOilProps() {
        return new BaseFlowingFluid.Properties(CRUDE_OIL_TYPE, CRUDE_OIL, CRUDE_OIL_FLOWING)
                .block(CRUDE_OIL_BLOCK).bucket(CRUDE_OIL_BUCKET)
                .slopeFindDistance(2).levelDecreasePerBlock(2).tickRate(18);
    }

    // 2. Liquid Naphtha (EXU2-inspired volatile light-amber distillate fuel)
    public static final DeferredHolder<FluidType, FluidType> NAPHTHA_TYPE = FLUID_TYPES.register("naphtha",
            () -> new FluidType(FluidType.Properties.create()
                    .density(700).viscosity(600).temperature(310)
                    .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                    .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)));
    public static final DeferredHolder<Fluid, FlowingFluid> NAPHTHA =
            FLUIDS.register("naphtha", () -> new BaseFlowingFluid.Source(naphthaProps()));
    public static final DeferredHolder<Fluid, FlowingFluid> NAPHTHA_FLOWING =
            FLUIDS.register("naphtha_flowing", () -> new BaseFlowingFluid.Flowing(naphthaProps()));
    public static final DeferredBlock<LiquidBlock> NAPHTHA_BLOCK = ImperfectMaterials.BLOCKS.registerBlock(
            "naphtha_block", props -> new LiquidBlock(NAPHTHA.get(), props),
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).replaceable().noCollision()
                    .strength(100.0F).pushReaction(PushReaction.DESTROY).noLootTable().liquid());
    public static final DeferredItem<BucketItem> NAPHTHA_BUCKET = ImperfectMaterials.ITEMS.registerItem(
            "naphtha_bucket", props -> new BucketItem(NAPHTHA.get(), props),
            () -> new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1));

    private static BaseFlowingFluid.Properties naphthaProps() {
        return new BaseFlowingFluid.Properties(NAPHTHA_TYPE, NAPHTHA, NAPHTHA_FLOWING)
                .block(NAPHTHA_BLOCK).bucket(NAPHTHA_BUCKET)
                .slopeFindDistance(4).levelDecreasePerBlock(1).tickRate(3);
    }

    // 3. Sulfuric Acid (dense amber-yellow corrosive reagent)
    public static final DeferredHolder<FluidType, FluidType> SULFURIC_ACID_TYPE = FLUID_TYPES.register("sulfuric_acid_fluid",
            () -> new FluidType(FluidType.Properties.create()
                    .density(1840).viscosity(1400).temperature(315)
                    .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                    .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)));
    public static final DeferredHolder<Fluid, FlowingFluid> SULFURIC_ACID_FLUID =
            FLUIDS.register("sulfuric_acid_fluid", () -> new BaseFlowingFluid.Source(acidProps()));
    public static final DeferredHolder<Fluid, FlowingFluid> SULFURIC_ACID_FLOWING =
            FLUIDS.register("sulfuric_acid_flowing", () -> new BaseFlowingFluid.Flowing(acidProps()));
    public static final DeferredBlock<LiquidBlock> SULFURIC_ACID_BLOCK = ImperfectMaterials.BLOCKS.registerBlock(
            "sulfuric_acid_block", props -> new LiquidBlock(SULFURIC_ACID_FLUID.get(), props),
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.GOLD).replaceable().noCollision()
                    .strength(100.0F).pushReaction(PushReaction.DESTROY).noLootTable().liquid());
    public static final DeferredItem<BucketItem> SULFURIC_ACID_BUCKET = ImperfectMaterials.ITEMS.registerItem(
            "sulfuric_acid_bucket", props -> new BucketItem(SULFURIC_ACID_FLUID.get(), props),
            () -> new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1));

    private static BaseFlowingFluid.Properties acidProps() {
        return new BaseFlowingFluid.Properties(SULFURIC_ACID_TYPE, SULFURIC_ACID_FLUID, SULFURIC_ACID_FLOWING)
                .block(SULFURIC_ACID_BLOCK).bucket(SULFURIC_ACID_BUCKET)
                .slopeFindDistance(3).levelDecreasePerBlock(1).tickRate(6);
    }

    // 4. Liquid Latex (creamy white viscous polymer sap)
    public static final DeferredHolder<FluidType, FluidType> LIQUID_LATEX_TYPE = FLUID_TYPES.register("liquid_latex",
            () -> new FluidType(FluidType.Properties.create()
                    .density(980).viscosity(2200).temperature(295)
                    .sound(SoundActions.BUCKET_FILL, SoundEvents.BUCKET_FILL)
                    .sound(SoundActions.BUCKET_EMPTY, SoundEvents.BUCKET_EMPTY)));
    public static final DeferredHolder<Fluid, FlowingFluid> LIQUID_LATEX =
            FLUIDS.register("liquid_latex", () -> new BaseFlowingFluid.Source(latexProps()));
    public static final DeferredHolder<Fluid, FlowingFluid> LIQUID_LATEX_FLOWING =
            FLUIDS.register("liquid_latex_flowing", () -> new BaseFlowingFluid.Flowing(latexProps()));
    public static final DeferredBlock<LiquidBlock> LIQUID_LATEX_BLOCK = ImperfectMaterials.BLOCKS.registerBlock(
            "liquid_latex_block", props -> new LiquidBlock(LIQUID_LATEX.get(), props),
            () -> BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).replaceable().noCollision()
                    .strength(100.0F).pushReaction(PushReaction.DESTROY).noLootTable().liquid());
    public static final DeferredItem<BucketItem> LIQUID_LATEX_BUCKET = ImperfectMaterials.ITEMS.registerItem(
            "liquid_latex_bucket", props -> new BucketItem(LIQUID_LATEX.get(), props),
            () -> new Item.Properties().craftRemainder(Items.BUCKET).stacksTo(1));

    private static BaseFlowingFluid.Properties latexProps() {
        return new BaseFlowingFluid.Properties(LIQUID_LATEX_TYPE, LIQUID_LATEX, LIQUID_LATEX_FLOWING)
                .block(LIQUID_LATEX_BLOCK).bucket(LIQUID_LATEX_BUCKET)
                .slopeFindDistance(2).levelDecreasePerBlock(2).tickRate(12);
    }

    public static void register(IEventBus modEventBus) {
        FLUID_TYPES.register(modEventBus);
        FLUIDS.register(modEventBus);
    }

    private ModFluids() {}
}
