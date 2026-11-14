package me.swpie.impat.foundation.block;

import me.swpie.impat.ImperfectMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class CopperFurnaceBlock extends BaseEntityBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    private static final VoxelShape OVEN_SHAPE = Shapes.or(
            Block.box(1, 0, 1, 15, 2, 15),
            Block.box(2, 2, 2, 14, 12, 14),
            Block.box(1, 12, 1, 15, 14, 15),
            Block.box(6, 14, 6, 10, 16, 10));
    private static final VoxelShape BLOOMERY_SHAPE = Shapes.or(
            Block.box(1, 0, 1, 15, 3, 15),
            Block.box(2, 3, 2, 14, 9, 14),
            Block.box(3, 9, 3, 13, 13, 13),
            Block.box(4, 13, 4, 12, 16, 12));

    public CopperFurnaceBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false));
    }

    @Override
    public CopperFurnaceEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new CopperFurnaceEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        return level instanceof ServerLevel server
                ? createTickerHelper(type, ImperfectMaterials.COPPER_FURNACE.get(),
                        (world, pos, currentState, entity) -> entity.tick(server, pos, currentState))
                : null;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        return defaultBlockState().setValue(FACING, context.getHorizontalDirection().getOpposite());
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT);
    }

    @Override
    protected BlockState rotate(BlockState state, Rotation rotation) {
        return state.setValue(FACING, rotation.rotate(state.getValue(FACING)));
    }

    @Override
    protected BlockState mirror(BlockState state, Mirror mirror) {
        return rotate(state, mirror.getRotation(state.getValue(FACING)));
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return isRoaster(state) ? OVEN_SHAPE : BLOOMERY_SHAPE;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (CopperFurnaceEntity.isFuel(stack, state) || CopperFurnaceEntity.accepts(stack, state)) {
            if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof CopperFurnaceEntity machine) {
                machine.loadOrFire(serverPlayer, stack, state);
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer && level.getBlockEntity(pos) instanceof CopperFurnaceEntity machine) {
            machine.inspectOrCollect(serverPlayer, state);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (!state.getValue(LIT)) {
            return;
        }
        boolean roasting = isRoaster(state);
        Direction front = state.getValue(FACING);
        double x = pos.getX() + 0.5;
        double y = pos.getY();
        double z = pos.getZ() + 0.5;
        if (random.nextInt(4) == 0) {
            level.playLocalSound(x, y + 0.5, z,
                    (roasting ? ImperfectMaterials.ROAST_DRAFT : ImperfectMaterials.BLOOMERY_DRAFT).get(),
                    SoundSource.BLOCKS, 0.65F, 0.92F + random.nextFloat() * 0.16F, false);
        }
        double spread = (random.nextDouble() - 0.5) * 0.32;
        double frontX = x + front.getStepX() * 0.51 + front.getStepZ() * spread;
        double frontZ = z + front.getStepZ() * 0.51 + front.getStepX() * spread;
        level.addParticle(roasting ? ParticleTypes.SMOKE : ParticleTypes.LARGE_SMOKE,
                x, y + 1.02, z,
                0.0, 0.03, 0.0);
        level.addParticle(roasting ? ParticleTypes.SMALL_FLAME : ParticleTypes.FLAME,
                frontX, y + (roasting ? 0.42 : 0.34), frontZ, 0.0, 0.008, 0.0);
        if (!roasting && random.nextBoolean()) {
            level.addParticle(ParticleTypes.LAVA, frontX, y + 0.29, frontZ, 0.0, 0.0, 0.0);
        }
    }

    static boolean isRoaster(BlockState state) {
        return state.is(ImperfectMaterials.ROASTING_OVEN.get());
    }
}
