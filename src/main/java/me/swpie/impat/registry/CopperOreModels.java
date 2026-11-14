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
import net.minecraft.world.level.block.Blocks;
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
public final class CopperOreModels extends DelegateBlockStateModel {
    private static final StandaloneModelKey<BlockStateModel> STONE = new StandaloneModelKey<>(() -> "rich_copper_ore");
    private static final StandaloneModelKey<BlockStateModel> DEEPSLATE = new StandaloneModelKey<>(() -> "rich_deepslate_copper_ore");
    private final BlockStateModel rich;

    private CopperOreModels(BlockStateModel original, BlockStateModel rich) {
        super(original);
        this.rich = rich;
    }

    @SubscribeEvent
    static void registerModels(ModelEvent.RegisterStandalone event) {
        event.register(STONE, SimpleUnbakedStandaloneModel.blockStateModel(
                Identifier.fromNamespaceAndPath(ImperfectMaterials.MODID, "block/rich_copper_ore")));
        event.register(DEEPSLATE, SimpleUnbakedStandaloneModel.blockStateModel(
                Identifier.fromNamespaceAndPath(ImperfectMaterials.MODID, "block/rich_deepslate_copper_ore")));
    }

    @SubscribeEvent
    static void wrapModels(ModelEvent.ModifyBakingResult event) {
        var result = event.getBakingResult();
        var models = result.blockStateModels();
        var stone = result.standaloneModels().get(STONE);
        var deepslate = result.standaloneModels().get(DEEPSLATE);
        if (stone != null) {
            models.computeIfPresent(Blocks.COPPER_ORE.defaultBlockState(), (state, original) -> new CopperOreModels(original, stone));
        }
        if (deepslate != null) {
            models.computeIfPresent(Blocks.DEEPSLATE_COPPER_ORE.defaultBlockState(), (state, original) -> new CopperOreModels(original, deepslate));
        }
    }

    private BlockStateModel model(BlockPos pos) {
        return OreDeposit.isRichCopper(pos) ? rich : delegate;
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
