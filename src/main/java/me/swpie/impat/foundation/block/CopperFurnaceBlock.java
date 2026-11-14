package me.swpie.impat.foundation.block;

import me.swpie.impat.ImperfectMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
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
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import org.jspecify.annotations.Nullable;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class CopperFurnaceBlock extends PairedMachineBlock {
    public static final BooleanProperty LIT = BlockStateProperties.LIT;
    private static final VoxelShape OVEN_SHAPE = Shapes.or(
            Block.box(1, 0, 1, 15, 2, 15),
            Block.box(2, 2, 2, 14, 12, 14),
            Block.box(1, 12, 1, 15, 14, 15),
            Block.box(6, 14, 6, 10, 16, 10));
    private static final VoxelShape BLOOMERY_SHAPE = Shapes.or(
            Block.box(1, 0, 1, 15, 5, 15),
            Block.box(2, 5, 2, 14, 16, 14));
    private static final VoxelShape SHAFT_SHAPE = Shapes.or(
            Block.box(2, 0, 2, 14, 5, 14),
            Block.box(3, 5, 3, 13, 13, 13),
            Block.box(3, 13, 3, 13, 16, 5),
            Block.box(3, 13, 11, 13, 16, 13),
            Block.box(3, 13, 5, 5, 16, 11),
            Block.box(11, 13, 5, 13, 16, 11));

    public CopperFurnaceBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH).setValue(LIT, false).setValue(EXTENSION, false));
    }

    @Override
    public @Nullable CopperFurnaceEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(EXTENSION) ? null : new CopperFurnaceEntity(pos, state);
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
    Direction extensionDirection(BlockState state) {
        return isRoaster(state) ? null : Direction.UP;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, LIT, EXTENSION);
    }

    private boolean completeShaft(Level level, BlockPos pos, BlockState state, ServerPlayer player) {
        if (hasExtension(level, pos, state)) return true;
        // Existing worlds have single-block bloomeries. Finish the shaft on first use when clear.
        if (!level.isOutsideBuildHeight(pos.above()) && level.getBlockState(pos.above()).isAir()) {
            level.setBlockAndUpdate(pos.above(), state.setValue(EXTENSION, true));
            return true;
        }
        player.sendOverlayMessage(Component.translatable("machine.impmat.shaft_blocked"));
        return false;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return isRoaster(state) ? OVEN_SHAPE : state.getValue(EXTENSION) ? SHAFT_SHAPE : BLOOMERY_SHAPE;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (CopperFurnaceEntity.isFuel(stack, state) || CopperFurnaceEntity.accepts(stack, state)) {
            if (player instanceof ServerPlayer serverPlayer) {
                BlockPos base = controllerPos(pos, state);
                BlockState baseState = level.getBlockState(base);
                if (level.getBlockEntity(base) instanceof CopperFurnaceEntity machine && completeShaft(level, base, baseState, serverPlayer)) {
                    machine.loadOrFire(serverPlayer, stack, baseState);
                }
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (player instanceof ServerPlayer serverPlayer) {
            BlockPos base = controllerPos(pos, state);
            BlockState baseState = level.getBlockState(base);
            if (level.getBlockEntity(base) instanceof CopperFurnaceEntity machine && completeShaft(level, base, baseState, serverPlayer)) {
                machine.inspectOrCollect(serverPlayer, baseState);
            }
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (state.getValue(EXTENSION) || !state.getValue(LIT)) {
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
        if (roasting || hasExtension(level, pos, state)) {
            level.addParticle(roasting ? ParticleTypes.SMOKE : ParticleTypes.CAMPFIRE_COSY_SMOKE,
                    x + spread * 0.35, y + (roasting ? 1.02 : 2.02), z,
                    0.0, roasting ? 0.03 : 0.055, 0.0);
        }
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
