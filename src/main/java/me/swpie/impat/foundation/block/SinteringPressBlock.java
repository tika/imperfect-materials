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
import org.jspecify.annotations.Nullable;

/**
 * Powder Metallurgy Sintering Press: fuses refractory metal & ceramic powders under
 * heat + pressure below their melting point to produce Tungsten Carbide and Sintered Ceramic Magnets!
 */
public final class SinteringPressBlock extends BaseEntityBlock {
    public static final MapCodec<SinteringPressBlock> CODEC = simpleCodec(SinteringPressBlock::new);
    @Override protected MapCodec<SinteringPressBlock> codec() { return CODEC; }

    /** 0 = idle, 1 = sintering under pressure, 2 = sintered part ready. */
    public static final IntegerProperty STAGE = IntegerProperty.create("stage", 0, 2);

    public SinteringPressBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(STAGE, 0));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(STAGE);
    }

    @Override
    protected RenderShape getRenderShape(BlockState state) {
        return RenderShape.MODEL;
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new SinteringPressEntity(pos, state);
    }

    @Override
    public <T extends BlockEntity> @Nullable BlockEntityTicker<T> getTicker(
            Level level, BlockState state, BlockEntityType<T> type) {
        if (level.isClientSide()) return null;
        return createTickerHelper(type, ImperfectMaterials.SINTERING_PRESS_ENTITY.get(),
                (lvl, p, st, be) -> be.tick((ServerLevel) lvl, p, st));
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (level instanceof ServerLevel && player instanceof ServerPlayer sp
                && level.getBlockEntity(pos) instanceof SinteringPressEntity press) {
            if (press.useItem(sp, stack, state)) return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel && player instanceof ServerPlayer sp
                && level.getBlockEntity(pos) instanceof SinteringPressEntity press) {
            press.interact(sp, state);
        }
        return InteractionResult.SUCCESS;
    }
}
