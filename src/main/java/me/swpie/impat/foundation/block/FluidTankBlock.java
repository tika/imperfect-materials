package me.swpie.impat.foundation.block;

import com.mojang.serialization.MapCodec;
import me.swpie.impat.ImperfectMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Industrial 16,000 mB (16-bucket) glass-walled Workshop Fluid Tank.
 * Exposes NeoForge {@code Capabilities.Fluid.BLOCK}, supports bucket I/O, and
 * auto-drains downward into stacked Fluid Tanks below to form tall multi-block fluid columns.
 */
public final class FluidTankBlock extends BaseEntityBlock {
    public static final MapCodec<FluidTankBlock> CODEC = simpleCodec(FluidTankBlock::new);
    @Override protected MapCodec<FluidTankBlock> codec() { return CODEC; }

    /** Visual fluid fill level: 0 = empty, 1..4 = quarter increments up to 16,000 mB. */
    public static final IntegerProperty LEVEL = IntegerProperty.create("level", 0, 4);
    /** Visual fluid tint: 0 = water, 1 = crude oil, 2 = naphtha / sulfuric acid, 3 = liquid latex. */
    public static final IntegerProperty FLUID_KIND = IntegerProperty.create("fluid", 0, 3);
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 16, 15);

    public FluidTankBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(LEVEL, 0).setValue(FLUID_KIND, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(LEVEL, FLUID_KIND);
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
        return new FluidTankEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return createTickerHelper(type, ImperfectMaterials.FLUID_TANK_ENTITY.get(),
                (lvl, p, st, be) -> be.tick((ServerLevel) lvl, p, st));
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (level instanceof ServerLevel && player instanceof ServerPlayer sp
                && level.getBlockEntity(pos) instanceof FluidTankEntity tank) {
            if (tank.useItem(sp, stack, state)) return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel && player instanceof ServerPlayer sp
                && level.getBlockEntity(pos) instanceof FluidTankEntity tank) {
            tank.inspect(sp);
        }
        return InteractionResult.SUCCESS;
    }
}
