package me.swpie.impat.foundation.block;

import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.sim.LatexTapCycle;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class TappedRubberLogEntity extends BlockEntity {
    private final LatexTapCycle cycle = new LatexTapCycle();

    public TappedRubberLogEntity(BlockPos pos, BlockState state) {
        super(ImperfectMaterials.TAPPED_RUBBER_LOG_ENTITY.get(), pos, state);
    }

    public LatexTapCycle cycle() {
        return cycle;
    }

    void tick(ServerLevel level, BlockPos pos, BlockState state) {
        int prevFill = cycle.fill();
        int prevTicks = cycle.progressTicks();
        cycle.tick();
        if (cycle.fill() != prevFill || cycle.progressTicks() != prevTicks) {
            setChanged();
        }
        if (state.getValue(TappedRubberLogBlock.FILL) != cycle.fill()) {
            level.setBlock(pos, state.setValue(TappedRubberLogBlock.FILL, cycle.fill()), Block.UPDATE_CLIENTS);
        }
    }

    void interact(ServerPlayer player, BlockState state) {
        if (!(level instanceof ServerLevel server)) return;
        if (player.isShiftKeyDown()) {
            boolean hadLatex = cycle.collect();
            server.setBlock(worldPosition, ImperfectMaterials.RUBBER_LOG.get().defaultBlockState()
                    .setValue(RotatedPillarBlock.AXIS, Direction.Axis.Y), Block.UPDATE_ALL);
            player.getInventory().placeItemBackInInventory(
                    new ItemStack(ImperfectMaterials.LATEX_TAP.get()), false, Prediction.SERVER_ONLY);
            if (hadLatex) {
                player.getInventory().placeItemBackInInventory(
                        new ItemStack(ImperfectMaterials.RAW_LATEX.get()), false, Prediction.SERVER_ONLY);
            }
            server.playSound(null, worldPosition, SoundEvents.WOOD_BREAK, SoundSource.BLOCKS, 0.7F, 1.05F);
            return;
        }
        if (cycle.collect()) {
            setChanged();
            server.setBlock(worldPosition, state.setValue(TappedRubberLogBlock.FILL, 0), Block.UPDATE_CLIENTS);
            player.getInventory().placeItemBackInInventory(
                    new ItemStack(ImperfectMaterials.RAW_LATEX.get()), false, Prediction.SERVER_ONLY);
            server.playSound(null, worldPosition, SoundEvents.BOTTLE_FILL, SoundSource.BLOCKS, 0.85F, 1.0F);
            return;
        }
        player.sendOverlayMessage(Component.translatable("machine.impmat.latex_tap.filling", cycle.percent()));
    }

    @Override
    protected void saveAdditional(ValueOutput data) {
        super.saveAdditional(data);
        data.putInt("fill", cycle.fill());
        data.putInt("fill_ticks", cycle.progressTicks());
    }

    @Override
    protected void loadAdditional(ValueInput data) {
        super.loadAdditional(data);
        cycle.restore(data.getIntOr("fill", 0), data.getIntOr("fill_ticks", 0));
    }
}
