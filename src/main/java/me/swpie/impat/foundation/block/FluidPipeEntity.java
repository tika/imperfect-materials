package me.swpie.impat.foundation.block;

import me.swpie.impat.ImperfectMaterials;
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

/**
 * Brass Fluid Pipe with per-side Wrench I/O configuration (AUTO, EXTRACT, INSERT, DISABLED)
 * and anti-slosh equalization between connected Fluid Tanks.
 */
public final class FluidPipeEntity extends BlockEntity {
    public enum SideMode {
        AUTO("Auto (Equalize)"),
        EXTRACT("Extract (Pull)"),
        INSERT("Insert (Push)"),
        DISABLED("Disabled");

        private final String label;
        SideMode(String label) { this.label = label; }
        public String label() { return label; }
        public SideMode next() {
            SideMode[] v = values();
            return v[(ordinal() + 1) % v.length];
        }
    }

    private static final int BUFFER_MB = 1_000;
    private static final int FLOW_MB = 250;

    private final SideMode[] modes = {
            SideMode.AUTO, SideMode.AUTO, SideMode.AUTO,
            SideMode.AUTO, SideMode.AUTO, SideMode.AUTO
    };
    private int waterMb;

    public FluidPipeEntity(BlockPos pos, BlockState state) {
        super(ImperfectMaterials.FLUID_PIPE_ENTITY.get(), pos, state);
    }

    public SideMode mode(Direction dir) {
        return modes[dir.ordinal()];
    }

    void cycleSideMode(ServerPlayer player, Direction dir) {
        SideMode next = modes[dir.ordinal()].next();
        modes[dir.ordinal()] = next;
        setChanged();
        if (level instanceof ServerLevel server) {
            server.playSound(null, worldPosition, SoundEvents.COPPER_PLACE, SoundSource.BLOCKS, 0.7F, 1.25F);
        }
        String face = dir.getName().substring(0, 1).toUpperCase() + dir.getName().substring(1);
        player.sendOverlayMessage(Component.translatable("machine.impmat.fluid_pipe.mode", face, next.label()));
    }

    void tick(ServerLevel level, BlockPos pos) {
        int before = waterMb;
        Direction pulledFrom = null;
        int pulledTankLevel = Integer.MAX_VALUE;

        // Check if any connected side is an empty Quench Trough, an INSERT tank, or a lower-level AUTO tank
        boolean hasDemand = false;
        int lowestAutoTank = Integer.MAX_VALUE;
        for (Direction d : Direction.values()) {
            SideMode m = modes[d.ordinal()];
            if (m == SideMode.DISABLED || m == SideMode.EXTRACT) continue;
            BlockPos adj = pos.relative(d);
            BlockState adjState = level.getBlockState(adj);
            if (adjState.is(ImperfectMaterials.QUENCH_TROUGH.get()) && !adjState.getValue(QuenchTroughBlock.FILLED)) {
                hasDemand = true;
            }
            BlockEntity be = level.getBlockEntity(adj);
            if (be instanceof FluidPipeEntity other && other.waterMb + 100 < BUFFER_MB) {
                hasDemand = true;
            } else if (be instanceof FluidTankEntity tank && tank.waterAmount() < FluidTankEntity.CAPACITY_MB) {
                if (m == SideMode.INSERT) hasDemand = true;
                else lowestAutoTank = Math.min(lowestAutoTank, tank.waterAmount());
            }
        }

        // 1. Pull from EXTRACT tanks (always) or AUTO tanks (only if demand exists or this tank is fuller than another AUTO tank)
        if (waterMb < BUFFER_MB) {
            for (Direction d : Direction.values()) {
                SideMode m = modes[d.ordinal()];
                if (m != SideMode.EXTRACT && m != SideMode.AUTO) continue;
                BlockEntity be = level.getBlockEntity(pos.relative(d));
                if (be instanceof FluidTankEntity tank && tank.waterAmount() > 0) {
                    boolean canPull = m == SideMode.EXTRACT
                            || hasDemand
                            || (lowestAutoTank < Integer.MAX_VALUE && tank.waterAmount() > lowestAutoTank + FLOW_MB);
                    if (!canPull) continue;
                    int want = Math.min(FLOW_MB, BUFFER_MB - waterMb);
                    if (m == SideMode.AUTO && !hasDemand && lowestAutoTank < Integer.MAX_VALUE) {
                        want = Math.min(want, (tank.waterAmount() - lowestAutoTank) / 2);
                    }
                    if (want <= 0) continue;
                    int pulled = tank.extractWater(want);
                    if (pulled > 0) {
                        waterMb += pulled;
                        pulledFrom = d;
                        pulledTankLevel = tank.waterAmount();
                        if (waterMb >= BUFFER_MB) break;
                    }
                }
            }
        }

        // 2. Prioritize filling any adjacent empty Quench Trough
        if (waterMb >= 1000) {
            for (Direction d : Direction.values()) {
                SideMode m = modes[d.ordinal()];
                if (m == SideMode.DISABLED || m == SideMode.EXTRACT) continue;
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

        // 3. Push into INSERT tanks, neighbor Pipes, or strictly lower-level AUTO tanks (never sloshes!)
        if (waterMb > 0) {
            for (Direction d : Direction.values()) {
                SideMode m = modes[d.ordinal()];
                if (m == SideMode.DISABLED || m == SideMode.EXTRACT || d == pulledFrom) continue;
                BlockEntity be = level.getBlockEntity(pos.relative(d));
                if (be instanceof FluidPipeEntity other && other.waterMb + 100 < waterMb) {
                    int diff = (waterMb - other.waterMb) / 2;
                    int move = Math.min(FLOW_MB, diff);
                    other.waterMb += move;
                    waterMb -= move;
                    other.setChanged();
                } else if (be instanceof FluidTankEntity tank && tank.waterAmount() < FluidTankEntity.CAPACITY_MB) {
                    if (m == SideMode.INSERT || tank.waterAmount() < pulledTankLevel) {
                        int pushed = tank.insertWater(Math.min(FLOW_MB, waterMb));
                        waterMb -= pushed;
                    }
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
        for (int i = 0; i < modes.length; i++) {
            out.putInt("m_" + i, modes[i].ordinal());
        }
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        waterMb = Math.clamp(in.getIntOr("water_mb", 0), 0, BUFFER_MB);
        SideMode[] vals = SideMode.values();
        for (int i = 0; i < modes.length; i++) {
            modes[i] = vals[Math.clamp(in.getIntOr("m_" + i, 0), 0, vals.length - 1)];
        }
    }
}
