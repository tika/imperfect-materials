package me.swpie.impat;

import me.swpie.impat.foundation.ModDataComponents;
import me.swpie.impat.foundation.block.AerogelBlock;
import me.swpie.impat.foundation.block.AlloyCrucibleBlock;
import me.swpie.impat.foundation.block.AlloyCrucibleEntity;
import me.swpie.impat.foundation.block.AssayBlock;
import me.swpie.impat.foundation.block.BimetallicSwitchBlock;
import me.swpie.impat.foundation.block.BimetallicSwitchEntity;
import me.swpie.impat.foundation.block.CastingBasinBlock;
import me.swpie.impat.foundation.block.CastingBasinEntity;
import me.swpie.impat.foundation.block.CeramicJarBlock;
import me.swpie.impat.foundation.block.CeramicJarEntity;
import me.swpie.impat.foundation.block.CopperCableBlock;
import me.swpie.impat.foundation.block.CopperCableEntity;
import me.swpie.impat.foundation.block.CopperFurnaceBlock;
import me.swpie.impat.foundation.block.CopperFurnaceEntity;
import me.swpie.impat.foundation.block.CrystallizingDishBlock;
import me.swpie.impat.foundation.block.CrystallizingDishEntity;
import me.swpie.impat.foundation.block.CvdChamberBlock;
import me.swpie.impat.foundation.block.CvdChamberEntity;
import me.swpie.impat.foundation.block.DilatantPadBlock;
import me.swpie.impat.foundation.block.DynamoBlock;
import me.swpie.impat.foundation.block.DynamoEntity;
import me.swpie.impat.foundation.block.FluidPipeBlock;
import me.swpie.impat.foundation.block.FluidPipeEntity;
import me.swpie.impat.foundation.block.FluidTankBlock;
import me.swpie.impat.foundation.block.FluidTankEntity;
import me.swpie.impat.foundation.block.FluxLevitatorBlock;
import me.swpie.impat.foundation.block.FluxLevitatorEntity;
import me.swpie.impat.foundation.block.GasTankBlock;
import me.swpie.impat.foundation.block.GasTankEntity;
import me.swpie.impat.foundation.block.PiezoCrystalBlock;
import me.swpie.impat.foundation.block.QuenchTroughBlock;
import me.swpie.impat.foundation.block.RomanConcreteBlock;
import me.swpie.impat.foundation.block.RubberLogBlock;
import me.swpie.impat.foundation.block.SinteringPressBlock;
import me.swpie.impat.foundation.block.SinteringPressEntity;
import me.swpie.impat.foundation.block.SulfurVentBlock;
import me.swpie.impat.foundation.block.TappedRubberLogBlock;
import me.swpie.impat.foundation.block.TappedRubberLogEntity;
import me.swpie.impat.foundation.block.TripHammerBlock;
import me.swpie.impat.foundation.block.TripHammerEntity;
import me.swpie.impat.foundation.block.WaterPumpBlock;
import me.swpie.impat.foundation.block.WaterPumpEntity;
import me.swpie.impat.foundation.block.WaterwheelBlock;
import me.swpie.impat.foundation.block.WaterwheelEntity;
import me.swpie.impat.foundation.block.WorkshopLampBlock;
import me.swpie.impat.foundation.block.WorkshopLampEntity;
import me.swpie.impat.foundation.entity.FerrofluidSlime;
import me.swpie.impat.foundation.fluid.ModFluids;
import me.swpie.impat.foundation.item.FieldManualItem;
import me.swpie.impat.foundation.item.GradeStacks;
import me.swpie.impat.foundation.item.GradedItem;
import me.swpie.impat.foundation.item.CopperMineralItem;
import me.swpie.impat.foundation.item.NitinolPickaxeItem;
import me.swpie.impat.foundation.loot.OrePocketLoot;
import me.swpie.impat.foundation.loot.PlacedOre;
import me.swpie.impat.foundation.loot.WorkshopChestLoot;
import me.swpie.impat.foundation.utils.MaterialGrade;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.item.*;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.neoforge.event.entity.EntityAttributeCreationEvent;
import net.neoforged.neoforge.event.entity.RegisterSpawnPlacementsEvent;
import org.slf4j.Logger;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.random.WeightedList;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.item.ToolMaterial;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.TintedParticleLeavesBlock;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.levelgen.feature.ConfiguredFeature;
import java.util.Optional;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.capabilities.RegisterCapabilitiesEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.common.loot.IGlobalLootModifier;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import net.neoforged.neoforge.registries.NeoForgeRegistries;

// The value here should match an entry in the META-INF/neoforge.mods.toml file
@Mod(ImperfectMaterials.MODID)
public class ImperfectMaterials {
    // Define mod id in a common place for everything to reference
    public static final String MODID = "impmat";
    // Directly reference a slf4j logger
    public static final Logger LOGGER = LogUtils.getLogger();
    // Create a Deferred Register to hold Blocks which will all be registered under the "impmat" namespace
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(MODID);
    // Create a Deferred Register to hold Items which will all be registered under the "impmat" namespace
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(MODID);
    // Create a Deferred Register to hold CreativeModeTabs which will all be registered under the "impmat" namespace
    public static final DeferredRegister<CreativeModeTab> CREATIVE_MODE_TABS = DeferredRegister.create(Registries.CREATIVE_MODE_TAB, MODID);
    private static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, MODID);
    private static final DeferredHolder<SoundEvent, SoundEvent> ASSAY_TAP = SOUNDS.register(
            "block.assay_block.tap", SoundEvent::createVariableRangeEvent
    );

    private static final DeferredRegister<MapCodec<? extends IGlobalLootModifier>> LOOT_MODIFIERS =
            DeferredRegister.create(NeoForgeRegistries.Keys.GLOBAL_LOOT_MODIFIER_SERIALIZERS, MODID);

    private static final DeferredHolder<MapCodec<? extends IGlobalLootModifier>, MapCodec<OrePocketLoot>> ORE_POCKETS =
            LOOT_MODIFIERS.register("copper_samples", () -> OrePocketLoot.CODEC);
    private static final DeferredHolder<MapCodec<? extends IGlobalLootModifier>, MapCodec<WorkshopChestLoot>> WORKSHOP_CHESTS =
            LOOT_MODIFIERS.register("workshop_chest_loot", () -> WorkshopChestLoot.CODEC);

    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES =
            DeferredRegister.create(Registries.ENTITY_TYPE, MODID);

    public static final DeferredHolder<EntityType<?>, EntityType<FerrofluidSlime>> FERROFLUID_SLIME =
            ENTITIES.register("ferrofluid_slime", () -> EntityType.Builder.of(FerrofluidSlime::new, MobCategory.MONSTER)
                    .sized(0.52F, 0.52F).clientTrackingRange(10)
                    .build(ResourceKey.create(Registries.ENTITY_TYPE, Identifier.fromNamespaceAndPath(MODID, "ferrofluid_slime"))));
    public static final DeferredItem<SpawnEggItem> FERROFLUID_SLIME_SPAWN_EGG = ITEMS.registerItem(
            "ferrofluid_slime_spawn_egg",
            props -> new SpawnEggItem(props.spawnEgg(FERROFLUID_SLIME.get())),
            Item.Properties::new);

    public static final DeferredBlock<SinteringPressBlock> SINTERING_PRESS = BLOCKS.registerBlock(
            "sintering_press", SinteringPressBlock::new, properties -> properties.mapColor(MapColor.METAL)
                    .strength(3.0F).sound(SoundType.METAL).requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK)
                    .lightLevel(state -> state.getValue(SinteringPressBlock.STAGE) == 1 ? 10 : 0));
    public static final DeferredItem<BlockItem> SINTERING_PRESS_ITEM = ITEMS.registerSimpleBlockItem(SINTERING_PRESS);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<SinteringPressEntity>> SINTERING_PRESS_ENTITY =
            BLOCK_ENTITIES.register("sintering_press", () -> new BlockEntityType<>(SinteringPressEntity::new, SINTERING_PRESS.get()));

    public static final DeferredItem<Item> FERROFLUID = ITEMS.registerSimpleItem("ferrofluid");
    public static final DeferredItem<Item> CERAMIC_MAGNET = ITEMS.registerSimpleItem("ceramic_magnet");
    public static final DeferredItem<Item> TUNGSTEN_CARBIDE = ITEMS.registerSimpleItem("tungsten_carbide");

    public static final DeferredHolder<SoundEvent, SoundEvent> ROAST_DRAFT = machineSound("roasting_oven.draft");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLOOMERY_DRAFT = machineSound("bloomery.draft");
    public static final DeferredHolder<SoundEvent, SoundEvent> BATCH_READY = machineSound("copper_furnace.ready");
    public static final DeferredHolder<SoundEvent, SoundEvent> WATERWHEEL_TURN = machineSound("waterwheel.turn");
    public static final DeferredHolder<SoundEvent, SoundEvent> PUMP_LEAK = machineSound("water_pump.leak");
    public static final DeferredHolder<SoundEvent, SoundEvent> GASKET_SEAL = machineSound("water_pump.seal");
    public static final DeferredHolder<SoundEvent, SoundEvent> CABLE_BURNOUT = machineSound("copper_cable.burnout");
    public static final DeferredHolder<SoundEvent, SoundEvent> CRUCIBLE_MELT = machineSound("alloy_crucible.melt");
    public static final DeferredHolder<SoundEvent, SoundEvent> ZINC_VAPORIZE = machineSound("alloy_crucible.zinc_vaporize");
    public static final DeferredHolder<SoundEvent, SoundEvent> LINING_CRACK = machineSound("alloy_crucible.lining_crack");
    public static final DeferredHolder<SoundEvent, SoundEvent> PIEZO_CHIME = machineSound("piezo_crystal.chime");
    public static final DeferredHolder<SoundEvent, SoundEvent> QUENCH_SIZZLE = machineSound("quench_trough.sizzle");
    public static final DeferredHolder<SoundEvent, SoundEvent> DILATANT_ABSORB = machineSound("dilatant_pad.absorb");
    public static final DeferredHolder<SoundEvent, SoundEvent> GAS_CAPTURE = machineSound("chemistry.gas_capture");
    public static final DeferredHolder<SoundEvent, SoundEvent> ACID_BUBBLE = machineSound("chemistry.acid_bubble");
    public static final DeferredHolder<SoundEvent, SoundEvent> HYDROGEN_POP = machineSound("chemistry.hydrogen_pop");
    public static final DeferredHolder<SoundEvent, SoundEvent> JAR_POUR = machineSound("ceramic_jar.pour");
    public static final DeferredHolder<SoundEvent, SoundEvent> VENT_HISS = machineSound("sulfur_vent.hiss");

    public static final DeferredBlock<CeramicJarBlock> CERAMIC_JAR = BLOCKS.registerBlock(
            "ceramic_jar", CeramicJarBlock::new, properties -> properties.mapColor(MapColor.TERRACOTTA_ORANGE)
                    .strength(1.8F).sound(SoundType.DECORATED_POT).noOcclusion().pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> CERAMIC_JAR_ITEM = ITEMS.registerSimpleBlockItem(CERAMIC_JAR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CeramicJarEntity>> CERAMIC_JAR_ENTITY =
            BLOCK_ENTITIES.register("ceramic_jar", () -> new BlockEntityType<>(CeramicJarEntity::new, CERAMIC_JAR.get()));

    public static final DeferredBlock<FluidTankBlock> FLUID_TANK = BLOCKS.registerBlock(
            "fluid_tank", FluidTankBlock::new, properties -> properties.mapColor(MapColor.METAL)
                    .strength(2.5F).sound(SoundType.GLASS).noOcclusion().requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> FLUID_TANK_ITEM = ITEMS.registerSimpleBlockItem(FLUID_TANK);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluidTankEntity>> FLUID_TANK_ENTITY =
            BLOCK_ENTITIES.register("fluid_tank", () -> new BlockEntityType<>(FluidTankEntity::new, FLUID_TANK.get()));

    public static final DeferredBlock<FluidPipeBlock> FLUID_PIPE = BLOCKS.registerBlock(
            "fluid_pipe", FluidPipeBlock::new, properties -> properties.mapColor(MapColor.GOLD)
                    .strength(1.5F).sound(SoundType.COPPER).noOcclusion().pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> FLUID_PIPE_ITEM = ITEMS.registerSimpleBlockItem(FLUID_PIPE);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluidPipeEntity>> FLUID_PIPE_ENTITY =
            BLOCK_ENTITIES.register("fluid_pipe", () -> new BlockEntityType<>(FluidPipeEntity::new, FLUID_PIPE.get()));

    public static final DeferredBlock<GasTankBlock> GAS_TANK = BLOCKS.registerBlock(
            "gas_tank", GasTankBlock::new, properties -> properties.mapColor(MapColor.METAL)
                    .strength(3.0F).sound(SoundType.METAL).noOcclusion().requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> GAS_TANK_ITEM = ITEMS.registerSimpleBlockItem(GAS_TANK);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<GasTankEntity>> GAS_TANK_ENTITY =
            BLOCK_ENTITIES.register("gas_tank", () -> new BlockEntityType<>(GasTankEntity::new, GAS_TANK.get()));

    public static final DeferredBlock<CastingBasinBlock> CASTING_BASIN = BLOCKS.registerBlock(
            "casting_basin", CastingBasinBlock::new, properties -> properties.mapColor(MapColor.TERRACOTTA_ORANGE)
                    .strength(2.2F).sound(SoundType.STONE).noOcclusion().requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK)
                    .lightLevel(state -> state.getValue(CastingBasinBlock.STAGE) == 1 ? 11 : 0));
    public static final DeferredItem<BlockItem> CASTING_BASIN_ITEM = ITEMS.registerSimpleBlockItem(CASTING_BASIN);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CastingBasinEntity>> CASTING_BASIN_ENTITY =
            BLOCK_ENTITIES.register("casting_basin", () -> new BlockEntityType<>(CastingBasinEntity::new, CASTING_BASIN.get()));

    public static final DeferredBlock<BimetallicSwitchBlock> BIMETALLIC_SWITCH = BLOCKS.registerBlock(
            "bimetallic_switch", BimetallicSwitchBlock::new, properties -> properties.mapColor(MapColor.METAL)
                    .strength(1.8F).sound(SoundType.METAL).noOcclusion().pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> BIMETALLIC_SWITCH_ITEM = ITEMS.registerSimpleBlockItem(BIMETALLIC_SWITCH);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<BimetallicSwitchEntity>> BIMETALLIC_SWITCH_ENTITY =
            BLOCK_ENTITIES.register("bimetallic_switch", () -> new BlockEntityType<>(BimetallicSwitchEntity::new, BIMETALLIC_SWITCH.get()));

    public static final DeferredBlock<RomanConcreteBlock> ROMAN_CONCRETE = BLOCKS.registerBlock(
            "roman_concrete", RomanConcreteBlock::new, properties -> properties.mapColor(MapColor.SAND)
                    .strength(3.0F, 18.0F).sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredItem<BlockItem> ROMAN_CONCRETE_ITEM = ITEMS.registerSimpleBlockItem(ROMAN_CONCRETE);

    public static final DeferredBlock<CrystallizingDishBlock> CRYSTALLIZING_DISH = BLOCKS.registerBlock(
            "crystallizing_dish", CrystallizingDishBlock::new, properties -> properties.mapColor(MapColor.QUARTZ)
                    .strength(1.2F).sound(SoundType.GLASS).noOcclusion().pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> CRYSTALLIZING_DISH_ITEM = ITEMS.registerSimpleBlockItem(CRYSTALLIZING_DISH);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CrystallizingDishEntity>> CRYSTALLIZING_DISH_ENTITY =
            BLOCK_ENTITIES.register("crystallizing_dish", () -> new BlockEntityType<>(CrystallizingDishEntity::new, CRYSTALLIZING_DISH.get()));

    public static final DeferredItem<Item> BRONZE_DRAWPLATE = ITEMS.registerSimpleItem("bronze_drawplate");
    public static final DeferredItem<Item> COPPER_WIRE = ITEMS.registerSimpleItem("copper_wire");
    public static final DeferredItem<Item> SILVER_WIRE = ITEMS.registerSimpleItem("silver_wire");
    public static final DeferredItem<Item> COAL_COKE = ITEMS.registerSimpleItem("coal_coke");
    public static final DeferredItem<Item> LAB_GLASS = ITEMS.registerSimpleItem("lab_glass");

    // Investment Casting, Aerogel, CVD & Theoretical Metamaterials
    public static final DeferredBlock<AerogelBlock> AEROGEL_BLOCK = BLOCKS.registerBlock(
            "aerogel_block", AerogelBlock::new, properties -> properties.mapColor(MapColor.ICE)
                    .strength(0.4F).sound(SoundType.GLASS).noOcclusion());
    public static final DeferredItem<BlockItem> AEROGEL_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(AEROGEL_BLOCK);

    public static final DeferredBlock<CvdChamberBlock> CVD_CHAMBER = BLOCKS.registerBlock(
            "cvd_chamber", CvdChamberBlock::new, properties -> properties.mapColor(MapColor.METAL)
                    .strength(3.0F).sound(SoundType.METAL).noOcclusion().requiresCorrectToolForDrops()
                    .pushReaction(PushReaction.BLOCK)
                    .lightLevel(state -> state.getValue(CvdChamberBlock.STAGE) == 1 ? 14 : 0));
    public static final DeferredItem<BlockItem> CVD_CHAMBER_ITEM = ITEMS.registerSimpleBlockItem(CVD_CHAMBER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CvdChamberEntity>> CVD_CHAMBER_ENTITY =
            BLOCK_ENTITIES.register("cvd_chamber", () -> new BlockEntityType<>(CvdChamberEntity::new, CVD_CHAMBER.get()));

    public static final DeferredBlock<FluxLevitatorBlock> FLUX_LEVITATOR = BLOCKS.registerBlock(
            "flux_levitator", FluxLevitatorBlock::new, properties -> properties.mapColor(MapColor.COLOR_CYAN)
                    .strength(3.5F).sound(SoundType.AMETHYST).noOcclusion().requiresCorrectToolForDrops()
                    .pushReaction(PushReaction.BLOCK).lightLevel(state -> 12));
    public static final DeferredItem<BlockItem> FLUX_LEVITATOR_ITEM = ITEMS.registerSimpleBlockItem(FLUX_LEVITATOR);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<FluxLevitatorEntity>> FLUX_LEVITATOR_ENTITY =
            BLOCK_ENTITIES.register("flux_levitator", () -> new BlockEntityType<>(FluxLevitatorEntity::new, FLUX_LEVITATOR.get()));

    public static final DeferredItem<Item> WAX_PATTERN = ITEMS.registerSimpleItem("wax_pattern");
    public static final DeferredItem<Item> CERAMIC_SHELL = ITEMS.registerSimpleItem("ceramic_shell");
    public static final DeferredItem<Item> FIRED_INVESTMENT_MOLD = ITEMS.registerSimpleItem("fired_investment_mold");
    public static final DeferredItem<Item> PRECISION_COIL = ITEMS.registerSimpleItem("precision_coil");
    public static final DeferredItem<Item> TURBINE_IMPELLER = ITEMS.registerSimpleItem("turbine_impeller");
    public static final DeferredItem<Item> GRAPHENE_SHEET = ITEMS.registerSimpleItem("graphene_sheet");
    public static final DeferredItem<Item> SILICA_AEROGEL = ITEMS.registerSimpleItem("silica_aerogel");
    public static final DeferredItem<Item> SPLIT_OCTAHEDRON = ITEMS.registerSimpleItem("split_octahedron");
    public static final DeferredItem<Item> QUASICRYSTAL_CORE = ITEMS.registerSimpleItem("quasicrystal_core");
    public static final DeferredItem<Item> MOBIUS_RESONATOR = ITEMS.registerSimpleItem("mobius_resonator");

    public static final DeferredBlock<Block> OIL_SHALE = BLOCKS.registerBlock(
            "oil_shale", Block::new, properties -> properties.mapColor(MapColor.COLOR_BLACK)
                    .strength(2.4F, 4.0F).sound(SoundType.DEEPSLATE).requiresCorrectToolForDrops());
    public static final DeferredItem<BlockItem> OIL_SHALE_ITEM = ITEMS.registerSimpleBlockItem(OIL_SHALE);

    public static final DeferredBlock<SulfurVentBlock> SULFUR_VENT = BLOCKS.registerBlock(
            "sulfur_vent", SulfurVentBlock::new, properties -> properties.mapColor(MapColor.COLOR_YELLOW)
                    .strength(2.5F, 1200.0F).sound(SoundType.BASALT).noOcclusion().requiresCorrectToolForDrops());
    public static final DeferredItem<BlockItem> SULFUR_VENT_ITEM = ITEMS.registerSimpleBlockItem(SULFUR_VENT);

    public static final DeferredItem<Item> RAW_BITUMEN = ITEMS.registerSimpleItem("raw_bitumen");
    public static final DeferredItem<Item> TAR_PITCH = ITEMS.registerSimpleItem("tar_pitch");

    public static final DeferredBlock<QuenchTroughBlock> QUENCH_TROUGH = BLOCKS.registerBlock(
            "quench_trough", QuenchTroughBlock::new, properties -> properties.mapColor(MapColor.WOOD)
                    .strength(2.0F).sound(SoundType.WOOD).noOcclusion());
    public static final DeferredItem<BlockItem> QUENCH_TROUGH_ITEM = ITEMS.registerSimpleBlockItem(QUENCH_TROUGH);

    public static final DeferredBlock<DilatantPadBlock> DILATANT_PAD = BLOCKS.registerBlock(
            "dilatant_pad", DilatantPadBlock::new, properties -> properties.mapColor(MapColor.COLOR_BLACK)
                    .strength(1.2F).sound(SoundType.WOOL).noOcclusion());
    public static final DeferredItem<BlockItem> DILATANT_PAD_ITEM = ITEMS.registerSimpleBlockItem(DILATANT_PAD);

    public static final DeferredBlock<PiezoCrystalBlock> PIEZO_CRYSTAL = BLOCKS.registerBlock(
            "piezo_crystal", PiezoCrystalBlock::new, properties -> properties.mapColor(MapColor.QUARTZ)
                    .strength(2.0F).sound(SoundType.AMETHYST).noOcclusion().requiresCorrectToolForDrops()
                    .lightLevel(state -> state.getValue(PiezoCrystalBlock.PULSING) ? 12 : 0));
    public static final DeferredItem<BlockItem> PIEZO_CRYSTAL_ITEM = ITEMS.registerSimpleBlockItem(PIEZO_CRYSTAL);
    public static final DeferredItem<Item> CRYSTAL_SEED = ITEMS.registerSimpleItem("crystal_seed");

    public static final DeferredBlock<AlloyCrucibleBlock> ALLOY_CRUCIBLE = BLOCKS.registerBlock(
            "alloy_crucible", AlloyCrucibleBlock::new, properties -> properties.mapColor(MapColor.TERRACOTTA_ORANGE)
                    .strength(3.0F).noOcclusion().requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK)
                    .lightLevel(state -> {
                        int st = state.getValue(AlloyCrucibleBlock.STAGE);
                        return (st == 1 || st == 2) ? 13 : 0;
                    }));
    public static final DeferredItem<BlockItem> ALLOY_CRUCIBLE_ITEM = ITEMS.registerSimpleBlockItem(ALLOY_CRUCIBLE);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<AlloyCrucibleEntity>> ALLOY_CRUCIBLE_ENTITY =
            BLOCK_ENTITIES.register("alloy_crucible", () -> new BlockEntityType<>(AlloyCrucibleEntity::new, ALLOY_CRUCIBLE.get()));

    public static final DeferredBlock<CopperFurnaceBlock> ROASTING_OVEN = registerCopperFurnace("roasting_oven");
    public static final DeferredBlock<CopperFurnaceBlock> BLOOMERY = registerCopperFurnace("bloomery_brick");
    public static final DeferredItem<BlockItem> ROASTING_OVEN_ITEM = ITEMS.registerSimpleBlockItem(ROASTING_OVEN);
    public static final DeferredItem<BlockItem> BLOOMERY_ITEM = ITEMS.registerSimpleBlockItem(BLOOMERY);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CopperFurnaceEntity>> COPPER_FURNACE =
            BLOCK_ENTITIES.register("copper_furnace", () -> new BlockEntityType<>(
                    CopperFurnaceEntity::new, ROASTING_OVEN.get(), BLOOMERY.get()));

    public static final DeferredBlock<TripHammerBlock> TRIP_HAMMER = BLOCKS.registerBlock(
            "trip_hammer", TripHammerBlock::new, properties -> properties.mapColor(MapColor.METAL)
                    .strength(3.5F).noOcclusion().requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> TRIP_HAMMER_ITEM = ITEMS.registerSimpleBlockItem(TRIP_HAMMER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TripHammerEntity>> TRIP_HAMMER_ENTITY =
            BLOCK_ENTITIES.register("trip_hammer", () -> new BlockEntityType<>(TripHammerEntity::new, TRIP_HAMMER.get()));

    public static final DeferredBlock<WaterwheelBlock> WATERWHEEL = BLOCKS.registerBlock(
            "waterwheel", WaterwheelBlock::new, properties -> properties.mapColor(MapColor.WOOD)
                    .strength(2.5F).noOcclusion().requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> WATERWHEEL_ITEM = ITEMS.registerSimpleBlockItem(WATERWHEEL);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WaterwheelEntity>> WATERWHEEL_ENTITY =
            BLOCK_ENTITIES.register("waterwheel", () -> new BlockEntityType<>(WaterwheelEntity::new, WATERWHEEL.get()));

    public static final DeferredBlock<WaterPumpBlock> WATER_PUMP = BLOCKS.registerBlock(
            "water_pump", WaterPumpBlock::new, properties -> properties.mapColor(MapColor.METAL)
                    .strength(3.0F).noOcclusion().requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> WATER_PUMP_ITEM = ITEMS.registerSimpleBlockItem(WATER_PUMP);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WaterPumpEntity>> WATER_PUMP_ENTITY =
            BLOCK_ENTITIES.register("water_pump", () -> new BlockEntityType<>(WaterPumpEntity::new, WATER_PUMP.get()));

    public static final DeferredBlock<DynamoBlock> DYNAMO = BLOCKS.registerBlock(
            "dynamo", DynamoBlock::new, properties -> properties.mapColor(MapColor.METAL)
                    .strength(3.0F).noOcclusion().requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> DYNAMO_ITEM = ITEMS.registerSimpleBlockItem(DYNAMO);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<DynamoEntity>> DYNAMO_ENTITY =
            BLOCK_ENTITIES.register("dynamo", () -> new BlockEntityType<>(DynamoEntity::new, DYNAMO.get()));

    public static final DeferredBlock<CopperCableBlock> COPPER_CABLE = BLOCKS.registerBlock(
            "copper_cable", CopperCableBlock::new, properties -> properties.mapColor(MapColor.COLOR_BLACK)
                    .strength(1.0F).noOcclusion().pushReaction(PushReaction.BLOCK)
                    .lightLevel(state -> state.getValue(CopperCableBlock.HEAT) == 2 ? 7 : 0));
    public static final DeferredItem<BlockItem> COPPER_CABLE_ITEM = ITEMS.registerSimpleBlockItem(COPPER_CABLE);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CopperCableEntity>> COPPER_CABLE_ENTITY =
            BLOCK_ENTITIES.register("copper_cable", () -> new BlockEntityType<>(CopperCableEntity::new, COPPER_CABLE.get()));

    public static final DeferredBlock<WorkshopLampBlock> WORKSHOP_LAMP = BLOCKS.registerBlock(
            "workshop_lamp", WorkshopLampBlock::new, properties -> properties.mapColor(MapColor.METAL)
                    .strength(2.0F).noOcclusion().requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK)
                    .lightLevel(state -> state.getValue(WorkshopLampBlock.LIT) ? 15 : 0));
    public static final DeferredItem<BlockItem> WORKSHOP_LAMP_ITEM = ITEMS.registerSimpleBlockItem(WORKSHOP_LAMP);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WorkshopLampEntity>> WORKSHOP_LAMP_ENTITY =
            BLOCK_ENTITIES.register("workshop_lamp", () -> new BlockEntityType<>(WorkshopLampEntity::new, WORKSHOP_LAMP.get()));

    public static final ResourceKey<ConfiguredFeature<?, ?>> RUBBER_TREE_FEATURE = ResourceKey.create(
            Registries.CONFIGURED_FEATURE, Identifier.fromNamespaceAndPath(MODID, "rubber_tree"));
    public static final TreeGrower RUBBER_TREE_GROWER = new TreeGrower(
            "impmat:rubber",
            Optional.empty(),
            Optional.of(RUBBER_TREE_FEATURE),
            Optional.empty());

    public static final DeferredBlock<RubberLogBlock> RUBBER_LOG = BLOCKS.registerBlock(
            "rubber_log", RubberLogBlock::new, properties -> properties.mapColor(MapColor.SAND)
                    .strength(2.0F).sound(SoundType.WOOD).ignitedByLava());
    public static final DeferredItem<BlockItem> RUBBER_LOG_ITEM = ITEMS.registerSimpleBlockItem(RUBBER_LOG);

    public static final DeferredBlock<TappedRubberLogBlock> TAPPED_RUBBER_LOG = BLOCKS.registerBlock(
            "tapped_rubber_log", TappedRubberLogBlock::new, properties -> properties.mapColor(MapColor.SAND)
                    .strength(2.0F).sound(SoundType.WOOD).noOcclusion().pushReaction(PushReaction.BLOCK));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TappedRubberLogEntity>> TAPPED_RUBBER_LOG_ENTITY =
            BLOCK_ENTITIES.register("tapped_rubber_log", () -> new BlockEntityType<>(TappedRubberLogEntity::new, TAPPED_RUBBER_LOG.get()));

    public static final DeferredBlock<TintedParticleLeavesBlock> RUBBER_LEAVES = BLOCKS.registerBlock(
            "rubber_leaves", properties -> new TintedParticleLeavesBlock(0.01F, properties),
            properties -> properties.mapColor(MapColor.PLANT).strength(0.2F).randomTicks()
                    .sound(SoundType.GRASS).noOcclusion().isValidSpawn(Blocks::ocelotOrParrot)
                    .ignitedByLava().pushReaction(PushReaction.DESTROY));
    public static final DeferredItem<BlockItem> RUBBER_LEAVES_ITEM = ITEMS.registerSimpleBlockItem(RUBBER_LEAVES);

    public static final DeferredBlock<SaplingBlock> RUBBER_SAPLING = BLOCKS.registerBlock(
            "rubber_sapling", properties -> new SaplingBlock(RUBBER_TREE_GROWER, properties),
            properties -> properties.mapColor(MapColor.PLANT).noCollision().randomTicks()
                    .instabreak().sound(SoundType.GRASS).pushReaction(PushReaction.DESTROY));
    public static final DeferredItem<BlockItem> RUBBER_SAPLING_ITEM = ITEMS.registerSimpleBlockItem(RUBBER_SAPLING);

    public static final DeferredItem<Item> LATEX_TAP = ITEMS.registerSimpleItem("latex_tap");
    public static final DeferredItem<Item> RAW_LATEX = ITEMS.registerSimpleItem("raw_latex");
    public static final DeferredItem<Item> CURED_RUBBER = ITEMS.registerSimpleItem("cured_rubber");
    public static final DeferredItem<Item> RUBBER_GASKET = ITEMS.registerSimpleItem("rubber_gasket");
    public static final DeferredItem<FieldManualItem> FIELD_MANUAL = ITEMS.registerItem(
            "field_manual", FieldManualItem::new, () -> new Item.Properties().stacksTo(1));

    // Age 0-1 Chemistry, Ceramics & Instruments
    public static final DeferredItem<Item> SULFUR = ITEMS.registerSimpleItem("sulfur");
    public static final DeferredItem<Item> BONE_ASH = ITEMS.registerSimpleItem("bone_ash");
    public static final DeferredItem<Item> UNFIRED_CRUCIBLE = ITEMS.registerSimpleItem("unfired_crucible");
    public static final DeferredItem<Item> CLAY_CRUCIBLE = ITEMS.registerSimpleItem("clay_crucible");
    public static final DeferredItem<Item> FIREBRICK = ITEMS.registerSimpleItem("firebrick");
    public static final DeferredItem<Item> PYROMETER = ITEMS.registerItem(
            "pyrometer", Item::new, () -> new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> WRENCH = ITEMS.registerItem(
            "wrench", Item::new, () -> new Item.Properties().stacksTo(1));
    public static final DeferredItem<Item> FLUX_SINGULARITY = ITEMS.registerSimpleItem("flux_singularity");
    public static final ToolMaterial BRONZE_TOOL_MATERIAL = new ToolMaterial(
            BlockTags.INCORRECT_FOR_IRON_TOOL, 380, 6.5F, 2.0F, 14, ItemTags.IRON_TOOL_MATERIALS);
    public static final DeferredItem<Item> BRONZE_PICKAXE = ITEMS.registerItem(
            "bronze_pickaxe", Item::new, () -> new Item.Properties().pickaxe(BRONZE_TOOL_MATERIAL, 1.0F, -2.8F));

    // Modular Casting Molds, Cast Heads & Shape-Memory Nitinol
    public static final DeferredItem<Item> PICKAXE_MOLD = ITEMS.registerSimpleItem("pickaxe_mold");
    public static final DeferredItem<Item> BRONZE_PICKAXE_HEAD = ITEMS.registerSimpleItem("bronze_pickaxe_head");
    public static final DeferredItem<Item> BRASS_PICKAXE_HEAD = ITEMS.registerSimpleItem("brass_pickaxe_head");
    public static final DeferredItem<Item> SILVER_PICKAXE_HEAD = ITEMS.registerSimpleItem("silver_pickaxe_head");
    public static final DeferredItem<Item> NITINOL_INGOT = ITEMS.registerSimpleItem("nitinol_ingot");
    public static final ToolMaterial NITINOL_TOOL_MATERIAL = new ToolMaterial(
            BlockTags.INCORRECT_FOR_DIAMOND_TOOL, 512, 7.5F, 2.5F, 18, ItemTags.IRON_TOOL_MATERIALS);
    public static final DeferredItem<NitinolPickaxeItem> NITINOL_PICKAXE = ITEMS.registerItem(
            "nitinol_pickaxe", NitinolPickaxeItem::new, () -> new Item.Properties().pickaxe(NITINOL_TOOL_MATERIAL, 1.0F, -2.8F));

    private static DeferredHolder<SoundEvent, SoundEvent> machineSound(String id) {
        return SOUNDS.register("block." + id, SoundEvent::createVariableRangeEvent);
    }

    private static DeferredBlock<CopperFurnaceBlock> registerCopperFurnace(String name) {
        return BLOCKS.registerBlock(name, CopperFurnaceBlock::new,
                properties -> properties.mapColor(MapColor.TERRACOTTA_ORANGE)
                        .strength(3.5F).noOcclusion().requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK)
                        .lightLevel(state -> state.getValue(CopperFurnaceBlock.LIT) ? 13 : 0));
    }

    public static final DeferredBlock<AssayBlock> ASSAY_BLOCK = BLOCKS.registerBlock(
            "assay_block", properties -> new AssayBlock(properties, ASSAY_TAP),
            properties -> properties.mapColor(MapColor.TERRACOTTA_ORANGE).strength(1.5F).noOcclusion()
    );
    public static final DeferredItem<BlockItem> ASSAY_BLOCK_ITEM = ITEMS.registerSimpleBlockItem("assay_block", ASSAY_BLOCK);

    static {
        // The assay block was first registered as impmat:example_block; worlds saved then still load it.
        Identifier oldId = Identifier.fromNamespaceAndPath(MODID, "example_block");
        Identifier newId = Identifier.fromNamespaceAndPath(MODID, "assay_block");
        BLOCKS.addAlias(oldId, newId);
        ITEMS.addAlias(oldId, newId);
    }


    public static final DeferredBlock<Block> ZINC_ORE = registerOre("zinc_ore");
    public static final DeferredBlock<Block> DEEPSLATE_ZINC_ORE = BLOCKS.registerBlock(
            "deepslate_zinc_ore", Block::new,
            properties -> properties.mapColor(MapColor.DEEPSLATE).strength(4.5F, 3.0F)
                    .sound(SoundType.DEEPSLATE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> TIN_ORE = registerOre("tin_ore");
    public static final DeferredBlock<Block> GALENA_ORE = registerOre("galena_ore");
    public static final DeferredBlock<Block> DEEPSLATE_GALENA_ORE = BLOCKS.registerBlock(
            "deepslate_galena_ore", Block::new,
            properties -> properties.mapColor(MapColor.DEEPSLATE).strength(4.5F, 3.0F)
                    .sound(SoundType.DEEPSLATE).requiresCorrectToolForDrops());
    public static final DeferredBlock<Block> KAOLIN_ORE = BLOCKS.registerBlock(
            "kaolin_ore", Block::new,
            properties -> properties.mapColor(MapColor.QUARTZ).strength(0.8F).sound(SoundType.GRAVEL));
    public static final DeferredBlock<Block> LIMESTONE = BLOCKS.registerBlock(
            "limestone", Block::new,
            properties -> properties.mapColor(MapColor.SAND).strength(1.8F, 4.0F)
                    .sound(SoundType.STONE).requiresCorrectToolForDrops());
    public static final DeferredItem<BlockItem> ZINC_ORE_ITEM = ITEMS.registerSimpleBlockItem(ZINC_ORE);
    public static final DeferredItem<BlockItem> DEEPSLATE_ZINC_ORE_ITEM = ITEMS.registerSimpleBlockItem(DEEPSLATE_ZINC_ORE);
    public static final DeferredItem<BlockItem> TIN_ORE_ITEM = ITEMS.registerSimpleBlockItem(TIN_ORE);
    public static final DeferredItem<BlockItem> GALENA_ORE_ITEM = ITEMS.registerSimpleBlockItem(GALENA_ORE);
    public static final DeferredItem<BlockItem> DEEPSLATE_GALENA_ORE_ITEM = ITEMS.registerSimpleBlockItem(DEEPSLATE_GALENA_ORE);
    public static final DeferredItem<BlockItem> KAOLIN_ORE_ITEM = ITEMS.registerSimpleBlockItem(KAOLIN_ORE);
    public static final DeferredItem<BlockItem> LIMESTONE_ITEM = ITEMS.registerSimpleBlockItem(LIMESTONE);
    public static final DeferredItem<Item> RAW_ZINC = ITEMS.registerSimpleItem("raw_zinc");
    public static final DeferredItem<Item> RAW_TIN = ITEMS.registerSimpleItem("raw_tin");
    public static final DeferredItem<Item> RAW_GALENA = ITEMS.registerSimpleItem("raw_galena");
    public static final DeferredItem<GradedItem> ZINC_INGOT = ITEMS.registerItem("zinc_ingot", GradedItem::new, () -> new Item.Properties().stacksTo(64));
    public static final DeferredItem<GradedItem> TIN_INGOT = ITEMS.registerItem("tin_ingot", GradedItem::new, () -> new Item.Properties().stacksTo(64));
    public static final DeferredItem<GradedItem> LEAD_INGOT = ITEMS.registerItem("lead_ingot", GradedItem::new, () -> new Item.Properties().stacksTo(64));
    public static final DeferredItem<GradedItem> SILVER_INGOT = ITEMS.registerItem("silver_ingot", GradedItem::new, () -> new Item.Properties().stacksTo(64));
    public static final DeferredItem<GradedItem> BRASS_INGOT = ITEMS.registerItem("brass_ingot", GradedItem::new, () -> new Item.Properties().stacksTo(64));
    public static final DeferredItem<GradedItem> BRONZE_INGOT = ITEMS.registerItem("bronze_ingot", GradedItem::new, () -> new Item.Properties().stacksTo(64));
    public static final DeferredItem<Item> SOLDER_INGOT = ITEMS.registerSimpleItem("solder_ingot");
    public static final DeferredItem<Item> KAOLIN_CLAY = ITEMS.registerSimpleItem("kaolin_clay");
    public static final DeferredItem<Item> UNFIRED_PORCELAIN = ITEMS.registerSimpleItem("unfired_porcelain");
    public static final DeferredItem<Item> PORCELAIN = ITEMS.registerSimpleItem("porcelain");
    public static final DeferredItem<Item> QUICKLIME = ITEMS.registerSimpleItem("quicklime");
    public static final DeferredItem<Item> GAS_BOTTLE = ITEMS.registerSimpleItem("gas_bottle");
    public static final DeferredItem<Item> SO2_BOTTLE = ITEMS.registerSimpleItem("so2_bottle");
    public static final DeferredItem<Item> HYDROGEN_BOTTLE = ITEMS.registerSimpleItem("hydrogen_bottle");
    public static final DeferredItem<Item> SULFURIC_ACID = ITEMS.registerSimpleItem("sulfuric_acid");

    private static DeferredBlock<Block> registerOre(String name) {
        return BLOCKS.registerBlock(name, Block::new,
                properties -> properties.mapColor(MapColor.STONE).strength(3.0F, 3.0F).requiresCorrectToolForDrops());
    }

    public static final DeferredItem<Item> RAW_MALACHITE = ITEMS.registerItem("raw_malachite", CopperMineralItem::new);
    public static final DeferredItem<Item> RAW_CHALCOPYRITE = ITEMS.registerItem("raw_chalcopyrite", CopperMineralItem::new);
    public static final DeferredItem<Item> RAW_NATIVE_COPPER = ITEMS.registerItem("raw_native_copper", CopperMineralItem::new);
    public static final DeferredItem<Item> ROASTED_COPPER_DUST = ITEMS.registerSimpleItem("roasted_copper_dust");
    public static final DeferredItem<Item> COPPER_BLOOM = ITEMS.registerSimpleItem("copper_bloom");

    public static final DeferredItem<GradedItem> COPPER_INGOT =
            ITEMS.registerItem("copper_ingot", GradedItem::new,
                    () -> new Item.Properties().stacksTo(64));



    // Creates a creative tab with the id "impmat:example_tab" for the example item, that is placed after the combat tab
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> EXAMPLE_TAB = CREATIVE_MODE_TABS.register("example_tab", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.impmat"))
            .withTabsBefore(CreativeModeTabs.COMBAT)
            .icon(() -> FLUX_SINGULARITY.get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                // Guide & machines
                output.accept(FIELD_MANUAL.get());
                output.accept(WRENCH.get());
                output.accept(PYROMETER.get());
                output.accept(BRONZE_PICKAXE.get());
                output.accept(NITINOL_PICKAXE.get());
                output.accept(ROASTING_OVEN_ITEM.get());
                output.accept(BLOOMERY_ITEM.get());
                output.accept(ALLOY_CRUCIBLE_ITEM.get());
                output.accept(CASTING_BASIN_ITEM.get());
                output.accept(BIMETALLIC_SWITCH_ITEM.get());
                output.accept(CRYSTALLIZING_DISH_ITEM.get());
                output.accept(CVD_CHAMBER_ITEM.get());
                output.accept(SINTERING_PRESS_ITEM.get());
                output.accept(FLUX_LEVITATOR_ITEM.get());
                output.accept(FERROFLUID_SLIME_SPAWN_EGG.get());
                output.accept(AEROGEL_BLOCK_ITEM.get());
                output.accept(ROMAN_CONCRETE_ITEM.get());
                output.accept(BRONZE_DRAWPLATE.get());
                output.accept(CERAMIC_JAR_ITEM.get());
                output.accept(FLUID_TANK_ITEM.get());
                output.accept(FLUID_PIPE_ITEM.get());
                output.accept(GAS_TANK_ITEM.get());
                output.accept(QUENCH_TROUGH_ITEM.get());
                output.accept(PIEZO_CRYSTAL_ITEM.get());
                output.accept(DILATANT_PAD_ITEM.get());
                output.accept(TRIP_HAMMER_ITEM.get());
                output.accept(WATERWHEEL_ITEM.get());
                output.accept(WATER_PUMP_ITEM.get());
                output.accept(DYNAMO_ITEM.get());
                output.accept(COPPER_CABLE_ITEM.get());
                output.accept(WORKSHOP_LAMP_ITEM.get());
                // Rubber & polymers
                output.accept(RUBBER_LOG_ITEM.get());
                output.accept(RUBBER_LEAVES_ITEM.get());
                output.accept(RUBBER_SAPLING_ITEM.get());
                output.accept(LATEX_TAP.get());
                output.accept(RAW_LATEX.get());
                output.accept(CURED_RUBBER.get());
                output.accept(RUBBER_GASKET.get());
            }).build());

    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> MATERIALS_TAB = CREATIVE_MODE_TABS.register("materials_tab", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.impmat.materials"))
            .withTabsBefore(CreativeModeTabs.COMBAT)
            .icon(() -> COPPER_INGOT.get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                // Ores & raw minerals
                output.accept(RAW_MALACHITE.get());
                output.accept(RAW_CHALCOPYRITE.get());
                output.accept(RAW_NATIVE_COPPER.get());
                output.accept(ROASTED_COPPER_DUST.get());
                ItemStack bloom = new ItemStack(COPPER_BLOOM.get());
                bloom.set(ModDataComponents.PURITY.get(), 0.912F);
                output.accept(bloom);
                output.accept(ZINC_ORE_ITEM.get());
                output.accept(DEEPSLATE_ZINC_ORE_ITEM.get());
                output.accept(TIN_ORE_ITEM.get());
                output.accept(GALENA_ORE_ITEM.get());
                output.accept(DEEPSLATE_GALENA_ORE_ITEM.get());
                output.accept(KAOLIN_ORE_ITEM.get());
                output.accept(LIMESTONE_ITEM.get());
                output.accept(OIL_SHALE_ITEM.get());
                output.accept(SULFUR_VENT_ITEM.get());
                output.accept(RAW_ZINC.get());
                output.accept(RAW_TIN.get());
                output.accept(RAW_GALENA.get());
                output.accept(RAW_BITUMEN.get());
                output.accept(TAR_PITCH.get());
                output.accept(SULFUR.get());
                output.accept(BONE_ASH.get());
                output.accept(QUICKLIME.get());
                output.accept(KAOLIN_CLAY.get());
                output.accept(UNFIRED_CRUCIBLE.get());
                output.accept(CLAY_CRUCIBLE.get());
                output.accept(FIREBRICK.get());
                output.accept(UNFIRED_PORCELAIN.get());
                output.accept(PORCELAIN.get());
                output.accept(CRYSTAL_SEED.get());
                output.accept(SOLDER_INGOT.get());
                output.accept(NITINOL_INGOT.get());
                output.accept(COPPER_WIRE.get());
                output.accept(SILVER_WIRE.get());
                output.accept(COAL_COKE.get());
                output.accept(LAB_GLASS.get());
                output.accept(WAX_PATTERN.get());
                output.accept(CERAMIC_SHELL.get());
                output.accept(FIRED_INVESTMENT_MOLD.get());
                output.accept(PRECISION_COIL.get());
                output.accept(TURBINE_IMPELLER.get());
                output.accept(GRAPHENE_SHEET.get());
                output.accept(FERROFLUID.get());
                output.accept(CERAMIC_MAGNET.get());
                output.accept(TUNGSTEN_CARBIDE.get());
                output.accept(SILICA_AEROGEL.get());
                output.accept(SPLIT_OCTAHEDRON.get());
                output.accept(QUASICRYSTAL_CORE.get());
                output.accept(MOBIUS_RESONATOR.get());
                output.accept(FLUX_SINGULARITY.get());
                output.accept(PICKAXE_MOLD.get());
                output.accept(BRONZE_PICKAXE_HEAD.get());
                output.accept(BRASS_PICKAXE_HEAD.get());
                output.accept(SILVER_PICKAXE_HEAD.get());
                // Gases & reagents
                output.accept(GAS_BOTTLE.get());
                output.accept(SO2_BOTTLE.get());
                output.accept(HYDROGEN_BOTTLE.get());
                output.accept(SULFURIC_ACID.get());
                // Liquids & buckets
                output.accept(ModFluids.CRUDE_OIL_BUCKET.get());
                output.accept(ModFluids.NAPHTHA_BUCKET.get());
                output.accept(ModFluids.SULFURIC_ACID_BUCKET.get());
                output.accept(ModFluids.LIQUID_LATEX_BUCKET.get());
                // All quality variants (Crude -> Electrolytic) for each metal & alloy
                for (GradedItem ingot : new GradedItem[]{
                        COPPER_INGOT.get(), TIN_INGOT.get(), ZINC_INGOT.get(),
                        LEAD_INGOT.get(), SILVER_INGOT.get(), BRONZE_INGOT.get(), BRASS_INGOT.get()}) {
                    for (MaterialGrade grade : MaterialGrade.values()) {
                        ItemStack stack = new ItemStack(ingot);
                        GradeStacks.setGrade(stack, grade);
                        output.accept(stack);
                    }
                }
            }).build());

    // The constructor for the mod class is the first code that is run when your mod is loaded.
    // FML will recognize some parameter types like IEventBus or ModContainer and pass them in automatically.
    public ImperfectMaterials(IEventBus modEventBus, ModContainer modContainer) {
        // Register the commonSetup method for modloading
        modEventBus.addListener(this::commonSetup);

        // Register the Deferred Register to the mod event bus so blocks get registered
        SOUNDS.register(modEventBus);
        BLOCKS.register(modEventBus);
        BLOCK_ENTITIES.register(modEventBus);
        ENTITIES.register(modEventBus);
        modEventBus.addListener(this::registerEntityAttributes);
        modEventBus.addListener(this::registerSpawnPlacements);
        LOOT_MODIFIERS.register(modEventBus);
        PlacedOre.register(modEventBus);
        // Register the Deferred Register to the mod event bus so items get registered
        ITEMS.register(modEventBus);
        // Register the Deferred Register to the mod event bus so tabs get registered
        CREATIVE_MODE_TABS.register(modEventBus);

        ModDataComponents.register(modEventBus);
        ModFluids.register(modEventBus);

        // Register ourselves for server and other game events we are interested in.
        // Note that this is necessary if and only if we want *this* class (ImperfectMaterials) to respond directly to events.
        // Do not add this line if there are no @SubscribeEvent-annotated functions in this class, like onServerStarting() below.
        NeoForge.EVENT_BUS.register(this);

        // Register the item to a creative tab
        modEventBus.addListener(this::addCreative);
        modEventBus.addListener(this::registerCapabilities);

        // Register our mod's ModConfigSpec so that FML can create and load the config file for us
        modContainer.registerConfig(ModConfig.Type.COMMON, Config.SPEC);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        LOGGER.info("Imperfect Materials initialized (technicalTooltips={})",
                Config.TECHNICAL_TOOLTIPS.getAsBoolean());
    }

    private void registerEntityAttributes(EntityAttributeCreationEvent event) {
        event.put(FERROFLUID_SLIME.get(), FerrofluidSlime.createAttributes().build());
    }

    private void registerSpawnPlacements(RegisterSpawnPlacementsEvent event) {
        event.register(FERROFLUID_SLIME.get(), SpawnPlacementTypes.ON_GROUND,
                Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                (type, level, reason, pos, rand) -> pos.getY() < 40 && level.getRawBrightness(pos, 0) <= 7,
                RegisterSpawnPlacementsEvent.Operation.REPLACE);
    }

    private void registerCapabilities(RegisterCapabilitiesEvent event) {
        event.registerBlockEntity(Capabilities.Energy.BLOCK, DYNAMO_ENTITY.get(), (be, side) -> be.energyHandler());
        event.registerBlockEntity(Capabilities.Energy.BLOCK, WORKSHOP_LAMP_ENTITY.get(), (be, side) -> be.energyHandler());
        event.registerBlockEntity(Capabilities.Fluid.BLOCK, FLUID_TANK_ENTITY.get(), (be, side) -> be.fluidHandler());
    }

    private void addCreative(BuildCreativeModeTabContentsEvent event) {
    }

    // You can use SubscribeEvent and let the Event Bus discover methods to call
    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
    }
}
