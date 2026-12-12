package me.swpie.impat.foundation.block;

import me.swpie.impat.ImperfectMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;

public final class RubberLogBlock extends RotatedPillarBlock {
    public RubberLogBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected InteractionResult useItemOn(
            ItemStack stack, BlockState state, Level level, BlockPos pos, Player player, InteractionHand hand, BlockHitResult hit) {
        if (!stack.is(ImperfectMaterials.LATEX_TAP.get()) || state.getValue(AXIS) != Direction.Axis.Y) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (!level.isClientSide()) {
            Direction facing = hit.getDirection().getAxis().isHorizontal()
                    ? hit.getDirection()
                    : player.getDirection().getOpposite();
            BlockState tapped = ImperfectMaterials.TAPPED_RUBBER_LOG.get().defaultBlockState()
                    .setValue(TappedRubberLogBlock.FACING, facing)
                    .setValue(TappedRubberLogBlock.FILL, 0);
            level.setBlock(pos, tapped, Block.UPDATE_ALL);
            stack.consume(1, player);
            level.playSound(null, pos, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 0.85F, 1.1F);
        }
        return InteractionResult.SUCCESS;
    }
}
