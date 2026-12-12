package me.swpie.impat.foundation.block;

import com.mojang.serialization.MapCodec;
import me.swpie.impat.ImperfectMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

import java.util.Map;

public final class TripHammerBlock extends PairedMachineBlock {
    public static final MapCodec<TripHammerBlock> CODEC = simpleCodec(TripHammerBlock::new);
    @Override protected MapCodec<TripHammerBlock> codec() { return CODEC; }
    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 5);

    private static final VoxelShape FRAME = Shapes.or(
            Block.box(1, 0, 1, 15, 3, 16),
            Block.box(3, 3, 8, 6, 12, 14), Block.box(10, 3, 8, 13, 12, 14),
            Block.box(3, 12, 9, 6, 15, 13), Block.box(10, 12, 9, 13, 15, 13),
            Block.box(3, 15, 9, 13, 16, 13), Block.box(2, 8, 10, 14, 10, 12),
            Block.box(1, 4, 9, 3, 11, 15));
    private static final Map<Direction, VoxelShape> CRANK_UP = Shapes.rotateHorizontal(Shapes.or(FRAME,
            Block.box(6, 12, 10, 10, 15, 16), Block.box(0.75, 7, 8, 2.25, 9, 10),
            Block.box(0.75, 8.25, 5, 2.25, 9.75, 8), Block.box(0.25, 7.5, 3, 2.75, 10.5, 5)));
    private static final Map<Direction, VoxelShape> CRANK_DOWN = Shapes.rotateHorizontal(Shapes.or(FRAME,
            Block.box(6, 9, 10, 10, 12, 16), Block.box(0.75, 5, 8, 2.25, 9, 10),
            Block.box(0.75, 5.25, 5, 2.25, 6.75, 8), Block.box(0.25, 4.5, 3, 2.75, 7.5, 5)));
    private static final VoxelShape ANVIL = Shapes.or(Block.box(1, 0, 0, 15, 3, 15),
            Block.box(5, 3, 5, 11, 8, 11), Block.box(3, 8, 4, 13, 10, 12));
    private static final Map<Direction, VoxelShape> HAMMER_UP = Shapes.rotateHorizontal(Shapes.or(ANVIL,
            Block.box(6, 12, 0, 10, 15, 5), Block.box(5, 13, 5, 11, 16, 11)));
    private static final Map<Direction, VoxelShape> HAMMER_LOADED = Shapes.rotateHorizontal(Shapes.or(ANVIL,
            Block.box(6, 12, 0, 10, 15, 5), Block.box(5, 13, 5, 11, 16, 11), Block.box(5, 10, 5, 11, 12, 10)));
    private static final Map<Direction, VoxelShape> HAMMER_DOWN = Shapes.rotateHorizontal(Shapes.or(ANVIL,
            Block.box(6, 9, 0, 10, 12, 5), Block.box(5, 11.5, 5, 11, 14.5, 11), Block.box(5, 10, 5, 11, 11, 10)));

    public TripHammerBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH)
                .setValue(EXTENSION, false).setValue(STAGE, 0));
    }

    @Override
    Direction extensionDirection(BlockState state) {
        return state.getValue(FACING).getOpposite();
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, EXTENSION, STAGE);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        int stage = state.getValue(STAGE);
        Direction facing = state.getValue(FACING);
        boolean down = stage == 3 || stage == 4;
        if (!state.getValue(EXTENSION)) {
            return (down ? CRANK_DOWN : CRANK_UP).get(facing);
        }
        if (down) return HAMMER_DOWN.get(facing);
        return (stage == 0 ? HAMMER_UP : HAMMER_LOADED).get(facing);
    }

    @Override
    public @Nullable TripHammerEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(EXTENSION) ? null : new TripHammerEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level instanceof ServerLevel server
                ? createTickerHelper(type, ImperfectMaterials.TRIP_HAMMER_ENTITY.get(),
                        (world, pos, currentState, entity) -> entity.tick(server, pos, currentState))
                : null;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(ImperfectMaterials.COPPER_BLOOM.get())) return InteractionResult.TRY_WITH_EMPTY_HAND;
        if (player instanceof ServerPlayer serverPlayer) {
            BlockPos base = controllerPos(pos, state);
            if (level.getBlockEntity(base) instanceof TripHammerEntity hammer) {
                hammer.load(serverPlayer, stack, state.getValue(EXTENSION));
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer && level instanceof ServerLevel server) {
            BlockPos base = controllerPos(pos, state);
            if (level.getBlockEntity(base) instanceof TripHammerEntity hammer) {
                if (state.getValue(EXTENSION)) {
                    hammer.useAnvil(serverPlayer);
                } else {
                    hammer.crank(server, serverPlayer);
                }
            }
        }
        return InteractionResult.SUCCESS;
    }
}
