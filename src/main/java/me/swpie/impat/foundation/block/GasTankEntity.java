package me.swpie.impat.foundation.block;

import me.swpie.impat.ImperfectMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Pressurized Gas Cylinder storing up to 64 bottle-equivalents of SO2 (1) or H2 (2). */
public final class GasTankEntity extends BlockEntity {
    public static final int CAPACITY = 64;
    private int gasType; // 0 = empty, 1 = SO2, 2 = H2
    private int amount;

    public GasTankEntity(BlockPos pos, BlockState state) {
        super(ImperfectMaterials.GAS_TANK_ENTITY.get(), pos, state);
    }

    boolean useItem(ServerPlayer player, ItemStack held, BlockState state) {
        if (!(level instanceof ServerLevel server)) return false;

        int incoming = held.is(ImperfectMaterials.SO2_BOTTLE.get()) ? 1
                : held.is(ImperfectMaterials.HYDROGEN_BOTTLE.get()) ? 2 : 0;
        if (incoming != 0) {
            if (gasType != 0 && gasType != incoming) {
                player.sendOverlayMessage(Component.translatable("machine.impmat.gas_tank.mismatch", gasName()));
                return true;
            }
            if (amount >= CAPACITY) {
                player.sendOverlayMessage(Component.translatable("machine.impmat.gas_tank.full", gasName(), CAPACITY));
                return true;
            }
            gasType = incoming;
            amount++;
            held.consume(1, player);
            player.getInventory().placeItemBackInInventory(new ItemStack(ImperfectMaterials.GAS_BOTTLE.get()), false);
            setChanged();
            syncState(server, worldPosition, state);
            server.playSound(null, worldPosition, ImperfectMaterials.GAS_CAPTURE.get(), SoundSource.BLOCKS, 0.75F, 1.0F);
            inspect(player);
            return true;
        }

        if (held.is(ImperfectMaterials.GAS_BOTTLE.get()) && amount > 0 && gasType != 0) {
            ItemStack filled = new ItemStack(gasType == 1
                    ? ImperfectMaterials.SO2_BOTTLE.get()
                    : ImperfectMaterials.HYDROGEN_BOTTLE.get());
            held.consume(1, player);
            player.getInventory().placeItemBackInInventory(filled, false);
            amount--;
            if (amount == 0) gasType = 0;
            setChanged();
            syncState(server, worldPosition, state);
            server.playSound(null, worldPosition, ImperfectMaterials.GAS_CAPTURE.get(), SoundSource.BLOCKS, 0.75F, 1.15F);
            inspect(player);
            return true;
        }
        return false;
    }

    void inspect(ServerPlayer player) {
        if (amount <= 0 || gasType == 0) {
            player.sendOverlayMessage(Component.translatable("machine.impmat.gas_tank.empty"));
        } else {
            player.sendOverlayMessage(Component.translatable("machine.impmat.gas_tank.status", gasName(), amount, CAPACITY));
        }
    }

    private String gasName() {
        return gasType == 1 ? "SO₂" : gasType == 2 ? "H₂" : "Empty";
    }

    private void syncState(ServerLevel server, BlockPos pos, BlockState state) {
        if (state.getValue(GasTankBlock.GAS) != gasType) {
            server.setBlock(pos, state.setValue(GasTankBlock.GAS, gasType), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putInt("gas_type", gasType);
        out.putInt("amount", amount);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        amount = Math.clamp(in.getIntOr("amount", 0), 0, CAPACITY);
        gasType = amount == 0 ? 0 : Math.clamp(in.getIntOr("gas_type", 0), 0, 2);
    }
}
