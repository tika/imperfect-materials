package me.swpie.impat;

import me.swpie.impat.foundation.ModDataComponents;
import me.swpie.impat.foundation.block.AssayBlock;
import me.swpie.impat.foundation.block.CopperFurnaceBlock;
import me.swpie.impat.foundation.block.CopperFurnaceEntity;
import me.swpie.impat.foundation.block.TripHammerBlock;
import me.swpie.impat.foundation.block.TripHammerEntity;
import me.swpie.impat.foundation.block.WaterwheelBlock;
import me.swpie.impat.foundation.block.WaterwheelEntity;
import me.swpie.impat.foundation.item.GradeStacks;
import me.swpie.impat.foundation.item.GradedItem;
import me.swpie.impat.foundation.item.CopperMineralItem;
import me.swpie.impat.foundation.loot.OrePocketLoot;
import me.swpie.impat.foundation.loot.PlacedOre;
import me.swpie.impat.foundation.utils.MaterialGrade;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.*;
import org.slf4j.Logger;

import com.mojang.logging.LogUtils;
import com.mojang.serialization.MapCodec;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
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

    private static final DeferredRegister<BlockEntityType<?>> BLOCK_ENTITIES =
            DeferredRegister.create(Registries.BLOCK_ENTITY_TYPE, MODID);

    public static final DeferredHolder<SoundEvent, SoundEvent> ROAST_DRAFT = machineSound("roasting_oven.draft");
    public static final DeferredHolder<SoundEvent, SoundEvent> BLOOMERY_DRAFT = machineSound("bloomery.draft");
    public static final DeferredHolder<SoundEvent, SoundEvent> BATCH_READY = machineSound("copper_furnace.ready");

    public static final DeferredBlock<CopperFurnaceBlock> ROASTING_OVEN = registerCopperFurnace("roasting_oven");
    public static final DeferredBlock<CopperFurnaceBlock> BLOOMERY = registerCopperFurnace("bloomery_brick");
    public static final DeferredItem<BlockItem> ROASTING_OVEN_ITEM = ITEMS.registerSimpleBlockItem(ROASTING_OVEN);
    public static final DeferredItem<BlockItem> BLOOMERY_ITEM = ITEMS.registerSimpleBlockItem(BLOOMERY);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<CopperFurnaceEntity>> COPPER_FURNACE =
            BLOCK_ENTITIES.register("copper_furnace", () -> new BlockEntityType<>(
                    CopperFurnaceEntity::new, ROASTING_OVEN.get(), BLOOMERY.get()));

    public static final DeferredBlock<TripHammerBlock> TRIP_HAMMER = BLOCKS.registerBlock(
            "trip_hammer", TripHammerBlock::new, properties -> properties.mapColor(MapColor.METAL)
                    .strength(3.5F).noOcclusion().requiresCorrectToolForDrops().pushReaction(PushReaction.IMMOVEABLE));
    public static final DeferredItem<BlockItem> TRIP_HAMMER_ITEM = ITEMS.registerSimpleBlockItem(TRIP_HAMMER);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<TripHammerEntity>> TRIP_HAMMER_ENTITY =
            BLOCK_ENTITIES.register("trip_hammer", () -> new BlockEntityType<>(TripHammerEntity::new, TRIP_HAMMER.get()));

    public static final DeferredBlock<WaterwheelBlock> WATERWHEEL = BLOCKS.registerBlock(
            "waterwheel", WaterwheelBlock::new, properties -> properties.mapColor(MapColor.WOOD)
                    .strength(2.5F).noOcclusion().requiresCorrectToolForDrops().pushReaction(PushReaction.IMMOVEABLE));
    public static final DeferredItem<BlockItem> WATERWHEEL_ITEM = ITEMS.registerSimpleBlockItem(WATERWHEEL);
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WaterwheelEntity>> WATERWHEEL_ENTITY =
            BLOCK_ENTITIES.register("waterwheel", () -> new BlockEntityType<>(WaterwheelEntity::new, WATERWHEEL.get()));

    private static DeferredHolder<SoundEvent, SoundEvent> machineSound(String id) {
        return SOUNDS.register("block." + id, SoundEvent::createVariableRangeEvent);
    }

    private static DeferredBlock<CopperFurnaceBlock> registerCopperFurnace(String name) {
        return BLOCKS.registerBlock(name, CopperFurnaceBlock::new,
                properties -> properties.mapColor(MapColor.TERRACOTTA_ORANGE)
                        .strength(3.5F).noOcclusion().requiresCorrectToolForDrops().pushReaction(PushReaction.IMMOVEABLE)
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
    public static final DeferredBlock<Block> TIN_ORE = registerOre("tin_ore");
    public static final DeferredItem<BlockItem> ZINC_ORE_ITEM = ITEMS.registerSimpleBlockItem(ZINC_ORE);
    public static final DeferredItem<BlockItem> TIN_ORE_ITEM = ITEMS.registerSimpleBlockItem(TIN_ORE);
    public static final DeferredItem<Item> RAW_ZINC = ITEMS.registerSimpleItem("raw_zinc");
    public static final DeferredItem<Item> RAW_TIN = ITEMS.registerSimpleItem("raw_tin");
    public static final DeferredItem<Item> ZINC_INGOT = ITEMS.registerSimpleItem("zinc_ingot");
    public static final DeferredItem<Item> TIN_INGOT = ITEMS.registerSimpleItem("tin_ingot");
    public static final DeferredItem<Item> BRASS_INGOT = ITEMS.registerSimpleItem("brass_ingot");
    public static final DeferredItem<Item> BRONZE_INGOT = ITEMS.registerSimpleItem("bronze_ingot");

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
            .title(Component.translatable("itemGroup.impmat")) //The language key for the title of your CreativeModeTab
            .withTabsBefore(CreativeModeTabs.COMBAT)
            .icon(() -> COPPER_INGOT.get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                output.accept(ASSAY_BLOCK_ITEM.get());
                output.accept(ROASTING_OVEN_ITEM.get());
                output.accept(BLOOMERY_ITEM.get());
                output.accept(TRIP_HAMMER_ITEM.get());
                output.accept(WATERWHEEL_ITEM.get());
                output.accept(RAW_MALACHITE.get());
                output.accept(RAW_CHALCOPYRITE.get());
                output.accept(RAW_NATIVE_COPPER.get());
                output.accept(ZINC_ORE_ITEM.get());
                output.accept(TIN_ORE_ITEM.get());
                output.accept(RAW_ZINC.get());
                output.accept(RAW_TIN.get());
                output.accept(ZINC_INGOT.get());
                output.accept(TIN_INGOT.get());
                output.accept(BRASS_INGOT.get());
                output.accept(BRONZE_INGOT.get());
                output.accept(ROASTED_COPPER_DUST.get());
                ItemStack bloom = new ItemStack(COPPER_BLOOM.get());
                bloom.set(ModDataComponents.PURITY.get(), 0.912F);
                output.accept(bloom);
                for (MaterialGrade grade : MaterialGrade.values()) {
                    ItemStack stack = new ItemStack(COPPER_INGOT.get());
                    GradeStacks.setGrade(stack, grade); // IMPORTANT: sets grade component (and CMD mirror if you do that)
                    output.accept(stack);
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
        LOOT_MODIFIERS.register(modEventBus);
        PlacedOre.register(modEventBus);
        // Register the Deferred Register to the mod event bus so items get registered
        ITEMS.register(modEventBus);
        // Register the Deferred Register to the mod event bus so tabs get registered
        CREATIVE_MODE_TABS.register(modEventBus);

        ModDataComponents.register(modEventBus);

        // Register ourselves for server and other game events we are interested in.
        // Note that this is necessary if and only if we want *this* class (ImperfectMaterials) to respond directly to events.
        // Do not add this line if there are no @SubscribeEvent-annotated functions in this class, like onServerStarting() below.
        NeoForge.EVENT_BUS.register(this);

        // Register the item to a creative tab
        modEventBus.addListener(this::addCreative);

        // Register our mod's ModConfigSpec so that FML can create and load the config file for us
        modContainer.registerConfig(ModConfig.Type.LOCAL, Config.SPEC);
    }

    private void commonSetup(FMLCommonSetupEvent event) {
        // Some common setup code
        LOGGER.info("HELLO FROM COMMON SETUP");

        if (Config.LOG_DIRT_BLOCK.getAsBoolean()) {
            LOGGER.info("DIRT BLOCK >> {}", BuiltInRegistries.BLOCK.getKey(Blocks.DIRT));
        }

        LOGGER.info("{}{}", Config.MAGIC_NUMBER_INTRODUCTION.get(), Config.MAGIC_NUMBER.getAsInt());

        Config.ITEM_STRINGS.get().forEach((item) -> LOGGER.info("ITEM >> {}", item));
    }

    // Add the assay block to the building blocks tab
    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) {
            event.accept(ASSAY_BLOCK_ITEM);
        }
    }

    // You can use SubscribeEvent and let the Event Bus discover methods to call
    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        // Do something when the server starts
        LOGGER.info("HELLO from server starting");
    }
}
