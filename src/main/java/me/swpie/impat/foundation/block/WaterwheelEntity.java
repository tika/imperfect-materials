package me.swpie.impat.foundation.block;

import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.sim.WaterwheelDrive;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class WaterwheelEntity extends BlockEntity {
    private final WaterwheelDrive drive = new WaterwheelDrive();

    public WaterwheelEntity(BlockPos pos, BlockState state) {
        super(ImperfectMaterials.WATERWHEEL_ENTITY.get(), pos, state);
    }

    /** Read-only view for tests; change state through the world instead. */
    public WaterwheelDrive drive() {
        return drive;
    }

    void inspect(ServerPlayer player) {
        String key = drive.isSpinning() ? "machine.impmat.waterwheel.spinning" : "machine.impmat.waterwheel.needs_water";
        player.sendOverlayMessage(Component.translatable(key));
    }

    void tick(ServerLevel level, BlockPos pos, BlockState state) {
        boolean wasSpinning = drive.isSpinning();
        int previousCycle = drive.cycleTicks();
        boolean stroke = drive.tick(hasFlowingWater(level, pos));

        if (drive.isSpinning() != wasSpinning || drive.cycleTicks() != previousCycle) {
            setChanged();
        }
        if (state.getValue(WaterwheelBlock.SPINNING) != drive.isSpinning()) {
            level.setBlock(pos, state.setValue(WaterwheelBlock.SPINNING, drive.isSpinning()), Block.UPDATE_CLIENTS);
        }
        if (stroke) {
            level.playSound(null, pos, ImperfectMaterials.WATERWHEEL_TURN.get(), SoundSource.BLOCKS, 0.45F, 0.95F);
            driveAdjacentHammer(level, pos, state.getValue(WaterwheelBlock.FACING));
        }
    }

    private static boolean hasFlowingWater(ServerLevel level, BlockPos pos) {
        for (Direction direction : Direction.values()) {
            FluidState fluid = level.getFluidState(pos.relative(direction));
            if (fluid.is(FluidTags.WATER) && !fluid.isSource()) {
                return true;
            }
        }
        return false;
    }

    private static void driveAdjacentHammer(ServerLevel level, BlockPos pos, Direction facing) {
        for (Direction side : new Direction[]{facing, facing.getOpposite()}) {
            BlockPos neighbor = pos.relative(side);
            BlockState neighborState = level.getBlockState(neighbor);
            if (neighborState.is(ImperfectMaterials.TRIP_HAMMER.get())
                    && !neighborState.getValue(TripHammerBlock.EXTENSION)
                    && level.getBlockEntity(neighbor) instanceof TripHammerEntity hammer) {
                hammer.driveStroke(level);
                return;
            }
            if (neighborState.is(ImperfectMaterials.WATER_PUMP.get())
                    && level.getBlockEntity(neighbor) instanceof WaterPumpEntity pump) {
                pump.driveStroke(level);
                return;
            }
            if (neighborState.is(ImperfectMaterials.DYNAMO.get())
                    && level.getBlockEntity(neighbor) instanceof DynamoEntity dynamo) {
                dynamo.driveStroke();
                return;
            }
        }
    }

    @Override
    protected void saveAdditional(ValueOutput data) {
        super.saveAdditional(data);
        data.putBoolean("spinning", drive.isSpinning());
        data.putInt("cycle_ticks", drive.cycleTicks());
    }

    @Override
    protected void loadAdditional(ValueInput data) {
        super.loadAdditional(data);
        drive.restore(data.getBooleanOr("spinning", false), data.getIntOr("cycle_ticks", 0));
    }
}
