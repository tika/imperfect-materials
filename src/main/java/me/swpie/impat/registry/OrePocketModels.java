package me.swpie.impat.registry;

import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.foundation.loot.OreDeposit;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.client.renderer.block.dispatch.BlockStateModelPart;
import net.minecraft.client.resources.model.sprite.Material;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import java.util.function.Supplier;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.DelegateBlockStateModel;
import net.neoforged.neoforge.client.model.standalone.SimpleUnbakedStandaloneModel;
import net.neoforged.neoforge.client.model.standalone.StandaloneModelKey;
import org.jspecify.annotations.Nullable;

import java.util.List;

@EventBusSubscriber(modid = ImperfectMaterials.MODID, value = Dist.CLIENT)
public final class OrePocketModels extends DelegateBlockStateModel {
    private record OreModel(Supplier<? extends Block> block, Identifier modelId,
                            StandaloneModelKey<BlockStateModel> key) {
        private OreModel(Supplier<? extends Block> block, String name) {
            this(block, Identifier.fromNamespaceAndPath(ImperfectMaterials.MODID, "block/rich_" + name),
                    new StandaloneModelKey<>(() -> "rich_" + name));
        }
    }

    private static final List<OreModel> ORES = List.of(
            new OreModel(() -> Blocks.COPPER_ORE, "copper_ore"),
            new OreModel(() -> Blocks.DEEPSLATE_COPPER_ORE, "deepslate_copper_ore"),
            new OreModel(() -> Blocks.IRON_ORE, "iron_ore"),
            new OreModel(() -> Blocks.DEEPSLATE_IRON_ORE, "deepslate_iron_ore"),
            new OreModel(() -> Blocks.GOLD_ORE, "gold_ore"),
            new OreModel(() -> Blocks.DEEPSLATE_GOLD_ORE, "deepslate_gold_ore"),
            new OreModel(ImperfectMaterials.ZINC_ORE, "zinc_ore"),
            new OreModel(ImperfectMaterials.DEEPSLATE_ZINC_ORE, "deepslate_zinc_ore"),
            new OreModel(ImperfectMaterials.TIN_ORE, "tin_ore"));

    private final BlockStateModel rich;
    private final OreDeposit.Type type;

    private OrePocketModels(BlockStateModel original, BlockStateModel rich, OreDeposit.Type type) {
        super(original);
        this.rich = rich;
        this.type = type;
    }

    @SubscribeEvent
    static void registerModels(ModelEvent.RegisterStandalone event) {
        for (OreModel ore : ORES) {
            event.register(ore.key(), SimpleUnbakedStandaloneModel.blockStateModel(ore.modelId()));
        }
    }

    @SubscribeEvent
    static void wrapModels(ModelEvent.ModifyBakingResult event) {
        var result = event.getBakingResult();
        for (OreModel ore : ORES) {
            var state = ore.block().get().defaultBlockState();
            var type = OreDeposit.typeOf(state);
            var rich = result.standaloneModels().get(ore.key());
            if (type != null && rich != null) {
                result.blockStateModels().computeIfPresent(state, (key, original) -> new OrePocketModels(original, rich, type));
            }
        }
    }

    private BlockStateModel model(BlockPos pos) {
        return type.isRich(pos) ? rich : delegate;
    }

    @Override
    public @Nullable Object createGeometryKey(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random) {
        return model(pos).createGeometryKey(level, pos, state, random);
    }

    @Override
    public void collectParts(BlockAndTintGetter level, BlockPos pos, BlockState state, RandomSource random, List<BlockStateModelPart> parts) {
        model(pos).collectParts(level, pos, state, random, parts);
    }

    @Override
    public Material.Baked particleMaterial(BlockAndTintGetter level, BlockPos pos, BlockState state) {
        return model(pos).particleMaterial(level, pos, state);
    }
}
