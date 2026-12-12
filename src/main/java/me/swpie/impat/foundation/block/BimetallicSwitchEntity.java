package me.swpie.impat.foundation.block;

import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.foundation.utils.ThermalColors;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Monitors adjacent Alloy Crucibles and trips Redstone when temperature >= setpoint (300/900/1100 C). */
public final class BimetallicSwitchEntity extends BlockEntity {
    private static final int[] SETPOINTS = {300, 900, 1100};
    private int setpointIndex = 2; // Default 1100 C (protects 1150 C clay crucible linings!)

    public BimetallicSwitchEntity(BlockPos pos, BlockState state) {
        super(ImperfectMaterials.BIMETALLIC_SWITCH_ENTITY.get(), pos, state);
    }

    public int setpoint() {
        return SETPOINTS[setpointIndex];
    }

    void cycleSetpoint(ServerPlayer player) {
        setpointIndex = (setpointIndex + 1) % SETPOINTS.length;
        setChanged();
        if (level instanceof ServerLevel server) {
            server.playSound(null, worldPosition, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.65F, 1.15F);
        }
        player.sendOverlayMessage(Component.translatable(
                "machine.impmat.bimetallic_switch.setpoint", ThermalColors.format(setpoint())));
    }

    void tick(ServerLevel level, BlockPos pos, BlockState state) {
        int maxTemp = 20;
        for (Direction d : Direction.values()) {
            if (level.getBlockEntity(pos.relative(d)) instanceof AlloyCrucibleEntity crucible) {
                maxTemp = Math.max(maxTemp, crucible.temperature());
            }
        }
        boolean shouldTrip = maxTemp >= setpoint();
        if (state.getValue(BimetallicSwitchBlock.TRIPPED) != shouldTrip) {
            level.setBlock(pos, state.setValue(BimetallicSwitchBlock.TRIPPED, shouldTrip), Block.UPDATE_ALL);
            level.playSound(null, pos, SoundEvents.LEVER_CLICK, SoundSource.BLOCKS, 0.7F, shouldTrip ? 1.35F : 0.85F);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putInt("setpoint_idx", setpointIndex);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        setpointIndex = Math.clamp(in.getIntOr("setpoint_idx", 2), 0, SETPOINTS.length - 1);
    }
}
