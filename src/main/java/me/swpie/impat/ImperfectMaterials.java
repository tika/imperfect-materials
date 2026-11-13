package me.swpie.impat;

import me.swpie.impat.foundation.ModDataComponents;
import me.swpie.impat.foundation.block.AssayBlock;
import me.swpie.impat.foundation.item.GradeStacks;
import me.swpie.impat.foundation.item.GradedItem;
import me.swpie.impat.foundation.utils.MaterialGrade;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.*;
import net.minecraft.world.item.component.ItemLore;
import org.slf4j.Logger;

import java.util.Arrays;

import com.mojang.logging.LogUtils;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.MapColor;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.lifecycle.FMLCommonSetupEvent;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.BuildCreativeModeTabContentsEvent;
import net.neoforged.neoforge.event.server.ServerStartingEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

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

    // Keep the original registry ID so placed blocks and inventory stacks can still load.
    public static final DeferredBlock<AssayBlock> EXAMPLE_BLOCK = BLOCKS.registerBlock(
            "example_block", properties -> new AssayBlock(properties, ASSAY_TAP),
            properties -> properties.mapColor(MapColor.TERRACOTTA_ORANGE).strength(1.5F).noOcclusion()
    );
    // Creates a new BlockItem with the id "impmat:example_block", combining the namespace and path
    public static final DeferredItem<BlockItem> EXAMPLE_BLOCK_ITEM = ITEMS.registerSimpleBlockItem("example_block", EXAMPLE_BLOCK);


    private static final DeferredItem<Item> RAW_MALACHITE = registerCopperMaterial(
            "raw_malachite", "oxidized", "malachite");
    private static final DeferredItem<Item> RAW_CHALCOPYRITE = registerCopperMaterial(
            "raw_chalcopyrite", "sulfurous", "chalcopyrite");
    private static final DeferredItem<Item> RAW_NATIVE_COPPER = registerCopperMaterial(
            "raw_native_copper", "native", "native_copper");
    private static final DeferredItem<Item> ROASTED_COPPER_DUST = registerCopperMaterial(
            "roasted_copper_dust", "sulfur_free", "roasting_oven");
    public static final DeferredItem<Item> COPPER_BLOOM = registerCopperMaterial(
            "copper_bloom", "bloomery");

    public static final DeferredItem<GradedItem> COPPER_INGOT =
            ITEMS.registerItem("copper_ingot", GradedItem::new,
                    () -> new Item.Properties().stacksTo(64));

    // Creates a new food item with the id "impmat:example_id", nutrition 1 and saturation 2
    public static final DeferredItem<Item> EXAMPLE_ITEM = ITEMS.registerSimpleItem("example_item", p -> p.food(new FoodProperties.Builder()
            .alwaysEdible().nutrition(1).saturationModifier(2f).build()));


    // Creates a creative tab with the id "impmat:example_tab" for the example item, that is placed after the combat tab
    public static final DeferredHolder<CreativeModeTab, CreativeModeTab> EXAMPLE_TAB = CREATIVE_MODE_TABS.register("example_tab", () -> CreativeModeTab.builder()
            .title(Component.translatable("itemGroup.impmat")) //The language key for the title of your CreativeModeTab
            .withTabsBefore(CreativeModeTabs.COMBAT)
            .icon(() -> COPPER_INGOT.get().getDefaultInstance())
            .displayItems((parameters, output) -> {
                output.accept(EXAMPLE_BLOCK_ITEM.get());
                output.accept(EXAMPLE_ITEM.get());
                output.accept(RAW_MALACHITE.get());
                output.accept(RAW_CHALCOPYRITE.get());
                output.accept(RAW_NATIVE_COPPER.get());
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

    private static DeferredItem<Item> registerCopperMaterial(String id, String... tooltipKeys) {
        return ITEMS.registerSimpleItem(id, properties -> properties.component(DataComponents.LORE,
                new ItemLore(Arrays.stream(tooltipKeys)
                        .<Component>map(key -> Component.translatable("tooltip.impmat." + key))
                        .toList())));
    }

    // The constructor for the mod class is the first code that is run when your mod is loaded.
    // FML will recognize some parameter types like IEventBus or ModContainer and pass them in automatically.
    public ImperfectMaterials(IEventBus modEventBus, ModContainer modContainer) {
        // Register the commonSetup method for modloading
        modEventBus.addListener(this::commonSetup);

        // Register the Deferred Register to the mod event bus so blocks get registered
        SOUNDS.register(modEventBus);
        BLOCKS.register(modEventBus);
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

    // Add the example block item to the building blocks tab
    private void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() == CreativeModeTabs.BUILDING_BLOCKS) {
            event.accept(EXAMPLE_BLOCK_ITEM);
        }
    }

    // You can use SubscribeEvent and let the Event Bus discover methods to call
    @SubscribeEvent
    public void onServerStarting(ServerStartingEvent event) {
        // Do something when the server starts
        LOGGER.info("HELLO from server starting");
    }
}
