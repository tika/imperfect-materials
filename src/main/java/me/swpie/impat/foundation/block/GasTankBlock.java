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
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Industrial Pressurized Gas Cylinder: stores up to 64 bottle-equivalents of SO2 or H2 gas
 * with an empty-bottle return on fill and bottle refilling on demand.
 */
public final class GasTankBlock extends BaseEntityBlock {
    public static final MapCodec<GasTankBlock> CODEC = simpleCodec(GasTankBlock::new);
    @Override protected MapCodec<GasTankBlock> codec() { return CODEC; }

    /** 0 = empty, 1 = SO2 (yellow sight glass), 2 = H2 (cyan sight glass). */
    public static final IntegerProperty GAS = IntegerProperty.create("gas", 0, 2);

    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(3, 0, 3, 13, 13, 13),
            Block.box(5, 13, 5, 11, 15, 11),
            Block.box(7, 15, 7, 9, 16, 9)
    );

    public GasTankBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(GAS, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(GAS);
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
        return new GasTankEntity(pos, state);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (level instanceof ServerLevel && player instanceof ServerPlayer sp
                && level.getBlockEntity(pos) instanceof GasTankEntity tank) {
            if (tank.useItem(sp, stack, state)) return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel && player instanceof ServerPlayer sp
                && level.getBlockEntity(pos) instanceof GasTankEntity tank) {
            tank.inspect(sp);
        }
        return InteractionResult.SUCCESS;
    }
}
