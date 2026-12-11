package me.swpie.impat.lab.selftest;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import org.jspecify.annotations.Nullable;

/** A one-slot crate with one planted bug. See {@link PlantedBugs.Bug}. */
final class PlantedCrateBlock extends Block implements EntityBlock {
    final PlantedBugs.Bug bug;

    PlantedCrateBlock(Properties properties, PlantedBugs.Bug bug) {
        super(properties);
        this.bug = bug;
    }

    @Override
    public @Nullable BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return new PlantedCrateEntity(pos, state);
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof PlantedCrateEntity crate && crate.insert(stack, player)) {
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.getBlockEntity(pos) instanceof PlantedCrateEntity crate) crate.poke(player);
        return InteractionResult.SUCCESS;
    }

    @Override
    protected void spawnAfterBreak(BlockState state, ServerLevel level, BlockPos pos, ItemStack tool, boolean dropExperience) {
        super.spawnAfterBreak(state, level, pos, tool, dropExperience);
        // Planted: drops the contents here as well as on removal.
        if (bug == PlantedBugs.Bug.FRAGILE && level.getBlockEntity(pos) instanceof PlantedCrateEntity crate) {
            Block.popResource(level, pos, crate.getItem(0).copy());
        }
    }
}
