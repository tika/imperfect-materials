package me.swpie.impat.foundation.block;

import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.sim.DynamoSim;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.capabilities.Capabilities;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.transaction.Transaction;
import net.neoforged.neoforge.transfer.transaction.TransactionContext;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

public final class DynamoEntity extends BlockEntity {
    private static final int MAX_CABLE_HOPS = 16;

    private final DynamoSim sim = new DynamoSim();
    private final EnergyHandler energyHandler = new EnergyHandler() {
        @Override
        public long getAmountAsLong() {
            return sim.stored();
        }

        @Override
        public long getCapacityAsLong() {
            return DynamoSim.CAPACITY;
        }

        @Override
        public int insert(int amount, TransactionContext transaction) {
            return 0;
        }

        @Override
        public int extract(int amount, TransactionContext transaction) {
            int available = Math.min(amount, sim.stored());
            if (available > 0) {
                sim.extract(available);
                setChanged();
            }
            return available;
        }
    };

    public DynamoEntity(BlockPos pos, BlockState state) {
        super(ImperfectMaterials.DYNAMO_ENTITY.get(), pos, state);
    }

    public EnergyHandler energyHandler() {
        return energyHandler;
    }

    /** Called by an adjacent spinning {@link WaterwheelEntity} on each cam stroke. */
    void driveStroke() {
        sim.driveStroke();
        setChanged();
    }

    void inspect(ServerPlayer player) {
        if (sim.isGenerating()) {
            player.sendOverlayMessage(Component.translatable("machine.impmat.dynamo.generating", DynamoSim.OUTPUT_PER_TICK));
        } else {
            player.sendOverlayMessage(Component.translatable("machine.impmat.dynamo.idle"));
        }
    }

    void tick(ServerLevel level, BlockPos pos, BlockState state) {
        int prevStored = sim.stored();
        int prevActive = sim.activeTicks();
        sim.tick();

        if (sim.stored() > 0) {
            distributeEnergy(level, pos);
        }

        if (sim.stored() != prevStored || sim.activeTicks() != prevActive) {
            setChanged();
        }
        boolean generating = sim.isGenerating();
        if (state.getValue(DynamoBlock.GENERATING) != generating) {
            level.setBlock(pos, state.setValue(DynamoBlock.GENERATING, generating), Block.UPDATE_CLIENTS);
        }
    }

    private void distributeEnergy(ServerLevel level, BlockPos origin) {
        // 1. Direct adjacent sinks (0 hops)
        for (Direction dir : Direction.values()) {
            if (sim.stored() <= 0) return;
            BlockPos next = origin.relative(dir);
            if (level.getBlockEntity(next) instanceof CopperCableEntity || level.getBlockEntity(next) instanceof DynamoEntity) {
                continue;
            }
            pushToSink(level, next, dir.getOpposite(), sim.stored());
        }

        // 2. BFS through connected non-burned-out copper cables
        Map<BlockPos, Integer> hops = new HashMap<>();
        ArrayDeque<BlockPos> queue = new ArrayDeque<>();
        List<CopperCableEntity> traversedCables = new ArrayList<>();
        record SinkTarget(BlockPos pos, Direction side, int hopDistance) {}
        List<SinkTarget> sinks = new ArrayList<>();

        for (Direction dir : Direction.values()) {
            BlockPos neighbor = origin.relative(dir);
            if (level.getBlockEntity(neighbor) instanceof CopperCableEntity cable && !cable.isBurnedOut()) {
                hops.put(neighbor, 1);
                queue.add(neighbor);
                traversedCables.add(cable);
            }
        }

        while (!queue.isEmpty()) {
            BlockPos current = queue.poll();
            int dist = hops.get(current);
            for (Direction dir : Direction.values()) {
                BlockPos neighbor = current.relative(dir);
                if (neighbor.equals(origin) || hops.containsKey(neighbor)) continue;
                BlockEntity be = level.getBlockEntity(neighbor);
                if (be instanceof CopperCableEntity cable) {
                    if (!cable.isBurnedOut() && dist < MAX_CABLE_HOPS) {
                        hops.put(neighbor, dist + 1);
                        queue.add(neighbor);
                        traversedCables.add(cable);
                    }
                } else if (!(be instanceof DynamoEntity)) {
                    EnergyHandler cap = level.getCapability(Capabilities.Energy.BLOCK, neighbor, dir.getOpposite());
                    if (cap != null) {
                        sinks.add(new SinkTarget(neighbor, dir.getOpposite(), dist));
                    }
                }
            }
        }

        if (sinks.isEmpty() || sim.stored() <= 0) return;

        int totalSent = 0;
        int maxSinkHop = 1;
        for (SinkTarget sink : sinks) {
            if (sim.stored() <= 0) break;
            int sent = pushToSink(level, sink.pos(), sink.side(), sim.stored());
            if (sent > 0) {
                totalSent += sent;
                maxSinkHop = Math.max(maxSinkHop, sink.hopDistance());
            }
        }

        if (totalSent > 0) {
            for (CopperCableEntity cable : traversedCables) {
                cable.recordFlow(totalSent, maxSinkHop);
            }
        }
    }

    private int pushToSink(ServerLevel level, BlockPos targetPos, Direction side, int maxOffer) {
        EnergyHandler cap = level.getCapability(Capabilities.Energy.BLOCK, targetPos, side);
        if (cap == null || maxOffer <= 0) return 0;
        int accepted;
        try (Transaction tx = Transaction.openRoot()) {
            accepted = cap.insert(maxOffer, tx);
            if (accepted > 0) {
                tx.commit();
            }
        }
        if (accepted > 0) {
            sim.extract(accepted);
        }
        return accepted;
    }

    @Override
    protected void saveAdditional(ValueOutput data) {
        super.saveAdditional(data);
        data.putInt("energy", sim.stored());
        data.putInt("active_ticks", sim.activeTicks());
    }

    @Override
    protected void loadAdditional(ValueInput data) {
        super.loadAdditional(data);
        sim.restore(data.getIntOr("energy", 0), data.getIntOr("active_ticks", 0));
    }
}
