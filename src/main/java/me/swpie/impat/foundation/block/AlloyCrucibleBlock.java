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
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.jspecify.annotations.Nullable;

/**
 * Age 1 Alloy Crucible backed by {@link me.swpie.impat.sim.CrucibleSim}.
 * Supports Bronze alloying (3 Cu + 1 Sn), sealed Brass cementation (3 Cu + 1 Zn; unsealed Zinc
 * vaporizes at 907 C!), Sulfur vulcanization of Raw Latex, and Clay vs. Firebrick lining limits.
 */
public final class AlloyCrucibleBlock extends BaseEntityBlock {
    public static final MapCodec<AlloyCrucibleBlock> CODEC = simpleCodec(AlloyCrucibleBlock::new);
    @Override protected MapCodec<AlloyCrucibleBlock> codec() { return CODEC; }

    /** 0 = idle, 1 = firing/molten, 2 = output ready, 3 = clay lining cracked. */
    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 3);
    public static final BooleanProperty SEALED = BooleanProperty.create("sealed");
    public static final BooleanProperty FIREBRICK = BooleanProperty.create("firebrick");

    private static final VoxelShape SHAPE_OPEN = Shapes.or(
            Block.box(2, 0, 2, 14, 3, 14),
            Block.box(3, 3, 3, 13, 12, 13)
    );
    private static final VoxelShape SHAPE_SEALED = Shapes.or(
            SHAPE_OPEN,
            Block.box(3, 12, 3, 13, 14, 13),
            Block.box(6, 14, 6, 10, 15, 10)
    );

    public AlloyCrucibleBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any()
                .setValue(STAGE, 0)
                .setValue(SEALED, false)
                .setValue(FIREBRICK, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STAGE, SEALED, FIREBRICK);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return state.getValue(SEALED) ? SHAPE_SEALED : SHAPE_OPEN;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new AlloyCrucibleEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return createTickerHelper(type, ImperfectMaterials.ALLOY_CRUCIBLE_ENTITY.get(),
                (lvl, p, st, be) -> be.tick((ServerLevel) lvl, p, st));
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(ImperfectMaterials.PYROMETER.get())) {
            if (level instanceof ServerLevel && player instanceof ServerPlayer sp
                    && level.getBlockEntity(pos) instanceof AlloyCrucibleEntity crucible) {
                crucible.measureWithPyrometer(sp);
            }
            return InteractionResult.SUCCESS;
        }
        if (!(level.getBlockEntity(pos) instanceof AlloyCrucibleEntity crucible)) {
            return InteractionResult.PASS;
        }
        if (level instanceof ServerLevel && player instanceof ServerPlayer sp) {
            if (crucible.useItem(sp, stack, state)) {
                return InteractionResult.SUCCESS;
            }
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel && player instanceof ServerPlayer sp
                && level.getBlockEntity(pos) instanceof AlloyCrucibleEntity crucible) {
            crucible.interact(sp, state);
        }
        return InteractionResult.SUCCESS;
    }
}
