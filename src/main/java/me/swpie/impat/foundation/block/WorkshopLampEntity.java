package me.swpie.impat.foundation.block;

import me.swpie.impat.ImperfectMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.neoforged.neoforge.transfer.energy.EnergyHandler;
import net.neoforged.neoforge.transfer.energy.SimpleEnergyHandler;

public final class WorkshopLampEntity extends BlockEntity {
    public static final int DRAW_PER_TICK = 45;
    private static final int CAPACITY = 180;

    private final SimpleEnergyHandler energy = new SimpleEnergyHandler(CAPACITY, DRAW_PER_TICK, 0) {
        @Override
        protected void onEnergyChanged(int previousAmount) {
            setChanged();
        }
    };

    public WorkshopLampEntity(BlockPos pos, BlockState state) {
        super(ImperfectMaterials.WORKSHOP_LAMP_ENTITY.get(), pos, state);
    }

    public EnergyHandler energyHandler() {
        return energy;
    }

    void inspect(ServerPlayer player, BlockState state) {
        if (state.getValue(WorkshopLampBlock.LIT)) {
            player.sendOverlayMessage(Component.translatable("machine.impmat.workshop_lamp.lit", DRAW_PER_TICK));
        } else {
            player.sendOverlayMessage(Component.translatable("machine.impmat.workshop_lamp.unpowered", DRAW_PER_TICK));
        }
    }

    void tick(ServerLevel level, BlockPos pos, BlockState state) {
        int current = energy.getAmountAsInt();
        boolean lit;
        if (current >= DRAW_PER_TICK) {
            energy.set(current - DRAW_PER_TICK);
            setChanged();
            lit = true;
        } else {
            if (current > 0) {
                energy.set(0);
                setChanged();
            }
            lit = false;
        }
        if (state.getValue(WorkshopLampBlock.LIT) != lit) {
            level.setBlock(pos, state.setValue(WorkshopLampBlock.LIT, lit), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput data) {
        super.saveAdditional(data);
        data.putInt("energy", energy.getAmountAsInt());
    }

    @Override
    protected void loadAdditional(ValueInput data) {
        super.loadAdditional(data);
        energy.set(Math.clamp(data.getIntOr("energy", 0), 0, CAPACITY));
    }
}
