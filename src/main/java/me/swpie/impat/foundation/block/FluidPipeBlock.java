package me.swpie.impat.foundation.block;

import com.mojang.serialization.MapCodec;
import me.swpie.impat.ImperfectMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.ScheduledTickAccess;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.Map;

/**
 * 6-way smooth connected Brass Fluid Pipe: connects automatically to adjacent Fluid Pipes,
 * Fluid Tanks, Water Pumps, and Quench Troughs, transferring water across the network.
 */
public final class FluidPipeBlock extends BaseEntityBlock {
    public static final MapCodec<FluidPipeBlock> CODEC = simpleCodec(FluidPipeBlock::new);
    @Override protected MapCodec<FluidPipeBlock> codec() { return CODEC; }

    public static final BooleanProperty NORTH = BlockStateProperties.NORTH;
    public static final BooleanProperty SOUTH = BlockStateProperties.SOUTH;
    public static final BooleanProperty EAST = BlockStateProperties.EAST;
    public static final BooleanProperty WEST = BlockStateProperties.WEST;
    public static final BooleanProperty UP = BlockStateProperties.UP;
    public static final BooleanProperty DOWN = BlockStateProperties.DOWN;

    private static final Map<Direction, BooleanProperty> DIR_PROPS = Map.of(
            Direction.NORTH, NORTH, Direction.SOUTH, SOUTH,
            Direction.EAST, EAST, Direction.WEST, WEST,
            Direction.UP, UP, Direction.DOWN, DOWN
    );

    private static final VoxelShape CORE = Block.box(6, 6, 6, 10, 10, 10);
    private static final Map<Direction, VoxelShape> ARMS = Map.of(
            Direction.NORTH, Block.box(6, 6, 0, 10, 10, 6),
            Direction.SOUTH, Block.box(6, 6, 10, 10, 10, 16),
            Direction.WEST,  Block.box(0, 6, 6, 6, 10, 10),
            Direction.EAST,  Block.box(10, 6, 6, 16, 10, 10),
            Direction.DOWN,  Block.box(6, 0, 6, 10, 6, 10),
            Direction.UP,    Block.box(6, 10, 6, 10, 16, 10)
    );

    public FluidPipeBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(NORTH, false).setValue(SOUTH, false)
                .setValue(EAST, false).setValue(WEST, false)
                .setValue(UP, false).setValue(DOWN, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(NORTH, SOUTH, EAST, WEST, UP, DOWN);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return withConnections(defaultBlockState(), context.getLevel(), context.getClickedPos());
    }

    @Override
    protected BlockState updateShape(BlockState state, LevelReader level, ScheduledTickAccess ticks,
                                     BlockPos pos, Direction dir, BlockPos neighborPos,
                                     BlockState neighborState, RandomSource random) {
        return state.setValue(DIR_PROPS.get(dir), connectsTo(neighborState));
    }

    private static BlockState withConnections(BlockState state, LevelReader level, BlockPos pos) {
        for (Direction d : Direction.values()) {
            state = state.setValue(DIR_PROPS.get(d), connectsTo(level.getBlockState(pos.relative(d))));
        }
        return state;
    }

    static boolean connectsTo(BlockState neighbor) {
        return neighbor.is(ImperfectMaterials.FLUID_PIPE.get())
                || neighbor.is(ImperfectMaterials.FLUID_TANK.get())
                || neighbor.is(ImperfectMaterials.WATER_PUMP.get())
                || neighbor.is(ImperfectMaterials.QUENCH_TROUGH.get());
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        VoxelShape shape = CORE;
        for (Direction d : Direction.values()) {
            if (state.getValue(DIR_PROPS.get(d))) shape = Shapes.or(shape, ARMS.get(d));
        }
        return shape;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new FluidPipeEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return createTickerHelper(type, ImperfectMaterials.FLUID_PIPE_ENTITY.get(),
                (lvl, p, st, be) -> be.tick((ServerLevel) lvl, p));
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(ImperfectMaterials.WRENCH.get())) {
            if (level instanceof ServerLevel server && player instanceof ServerPlayer sp
                    && level.getBlockEntity(pos) instanceof FluidPipeEntity pipe) {
                Direction side = pickTargetSide(server, pos, hit);
                pipe.cycleSideMode(sp, side);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (player.isShiftKeyDown() && level instanceof ServerLevel server && player instanceof ServerPlayer sp
                && level.getBlockEntity(pos) instanceof FluidPipeEntity pipe) {
            Direction side = pickTargetSide(server, pos, hit);
            pipe.cycleSideMode(sp, side);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    /** Picks the clicked arm's direction if aimed near a connected arm, otherwise the clicked face. */
    private static Direction pickTargetSide(ServerLevel level, BlockPos pos, BlockHitResult hit) {
        double lx = hit.getLocation().x - pos.getX() - 0.5;
        double ly = hit.getLocation().y - pos.getY() - 0.5;
        double lz = hit.getLocation().z - pos.getZ() - 0.5;
        double ax = Math.abs(lx), ay = Math.abs(ly), az = Math.abs(lz);
        if (Math.max(ax, Math.max(ay, az)) > 0.18) {
            Direction arm = (ax >= ay && ax >= az) ? (lx > 0 ? Direction.EAST : Direction.WEST)
                    : (ay >= az ? (ly > 0 ? Direction.UP : Direction.DOWN)
                                : (lz > 0 ? Direction.SOUTH : Direction.NORTH));
            if (connectsTo(level.getBlockState(pos.relative(arm)))) return arm;
        }
        return hit.getDirection();
    }
}
