package me.swpie.impat.foundation.block;

import com.mojang.serialization.MapCodec;
import me.swpie.impat.ImperfectMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Quantum Flux-Pinning Superconductor Levitator (#10):
 * Projects a frictionless vertical Meissner levitation column up to 8 blocks high,
 * smoothly lifting players and items with zero fall damage!
 */
public final class FluxLevitatorBlock extends BaseEntityBlock {
    public static final MapCodec<FluxLevitatorBlock> CODEC = simpleCodec(FluxLevitatorBlock::new);
    @Override protected MapCodec<FluxLevitatorBlock> codec() { return CODEC; }

    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(1, 0, 1, 15, 5, 15),
            Block.box(4, 7, 4, 12, 13, 12)
    );

    public FluxLevitatorBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FluxLevitatorEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return createTickerHelper(type, ImperfectMaterials.FLUX_LEVITATOR_ENTITY.get(),
                (lvl, p, st, be) -> be.tick((ServerLevel) lvl, p));
    }
}
