package me.swpie.impat.foundation.block;

import me.swpie.impat.ImperfectMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Simple, deterministic Brass Fluid Pipe buffer moving water between Tanks, Pumps, and Quench Troughs. */
public final class FluidPipeEntity extends BlockEntity {
    private static final int BUFFER_MB = 1_000;
    private static final int FLOW_MB = 250;
    private int waterMb;

    public FluidPipeEntity(BlockPos pos, BlockState state) {
        super(ImperfectMaterials.FLUID_PIPE_ENTITY.get(), pos, state);
    }

    void tick(ServerLevel level, BlockPos pos) {
        int before = waterMb;
        Direction pulledFrom = null;

        // 1. Pull from adjacent Fluid Tanks (when pipe has room)
        if (waterMb < BUFFER_MB) {
            for (Direction d : Direction.values()) {
                BlockEntity be = level.getBlockEntity(pos.relative(d));
                if (be instanceof FluidTankEntity tank && tank.waterAmount() > 0) {
                    int want = Math.min(FLOW_MB, BUFFER_MB - waterMb);
                    int pulled = tank.extractWater(want);
                    if (pulled > 0) {
                        waterMb += pulled;
                        pulledFrom = d;
                        if (waterMb >= BUFFER_MB) break;
                    }
                }
            }
        }

        // 2. Prioritize filling any adjacent empty Quench Trough first
        if (waterMb >= 1000) {
            for (Direction d : Direction.values()) {
                BlockPos adj = pos.relative(d);
                BlockState adjState = level.getBlockState(adj);
                if (adjState.is(ImperfectMaterials.QUENCH_TROUGH.get())
                        && !adjState.getValue(QuenchTroughBlock.FILLED)) {
                    level.setBlock(adj, adjState.setValue(QuenchTroughBlock.FILLED, true), Block.UPDATE_ALL);
                    waterMb -= 1000;
                    if (waterMb < 1000) break;
                }
            }
        }

        // 3. Push into neighbor Pipes or downstream Tanks (never back into the tank we just pulled from)
        if (waterMb > 0) {
            for (Direction d : Direction.values()) {
                if (d == pulledFrom) continue;
                BlockEntity be = level.getBlockEntity(pos.relative(d));
                if (be instanceof FluidPipeEntity other && other.waterMb + 100 < waterMb) {
                    int diff = (waterMb - other.waterMb) / 2;
                    int move = Math.min(FLOW_MB, diff);
                    other.waterMb += move;
                    waterMb -= move;
                    other.setChanged();
                } else if (be instanceof FluidTankEntity tank && tank.waterAmount() < FluidTankEntity.CAPACITY_MB) {
                    int pushed = tank.insertWater(Math.min(FLOW_MB, waterMb));
                    waterMb -= pushed;
                }
                if (waterMb <= 0) break;
            }
        }

        if (waterMb != before) setChanged();
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putInt("water_mb", waterMb);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        waterMb = Math.clamp(in.getIntOr("water_mb", 0), 0, BUFFER_MB);
    }
}
