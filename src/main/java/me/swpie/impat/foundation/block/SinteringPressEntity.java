package me.swpie.impat.foundation.block;

import me.swpie.impat.ImperfectMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Powder Metallurgy Sintering Press entity:
 * - Coal Coke + Iron Ingot -> Tungsten Carbide (ultra-hard sintered refractory!)
 * - Ferrofluid + Iron Ingot -> Sintered Ceramic Magnet!
 */
public final class SinteringPressEntity extends BlockEntity {
    private static final int SINTER_TICKS = 60;

    private ItemStack first = ItemStack.EMPTY;
    private ItemStack output = ItemStack.EMPTY;
    private int remaining;

    public SinteringPressEntity(BlockPos pos, BlockState state) {
        super(ImperfectMaterials.SINTERING_PRESS_ENTITY.get(), pos, state);
    }

    boolean useItem(ServerPlayer player, ItemStack held, BlockState state) {
        if (!(level instanceof ServerLevel server) || !output.isEmpty()) return false;

        if (first.isEmpty() && (held.is(ImperfectMaterials.COAL_COKE.get()) || held.is(ImperfectMaterials.FERROFLUID.get()))) {
            first = held.copyWithCount(1);
            held.consume(1, player);
            setChanged();
            server.playSound(null, worldPosition, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.75F, 1.1F);
            player.sendOverlayMessage(Component.translatable("machine.impmat.sintering_press.loaded"));
            return true;
        }

        if (!first.isEmpty() && held.is(Items.IRON_INGOT)) {
            held.consume(1, player);
            output = first.is(ImperfectMaterials.FERROFLUID.get())
                    ? new ItemStack(ImperfectMaterials.CERAMIC_MAGNET.get(), 2)
                    : new ItemStack(ImperfectMaterials.TUNGSTEN_CARBIDE.get(), 2);
            first = ItemStack.EMPTY;
            remaining = SINTER_TICKS;
            setChanged();
            syncState(server, worldPosition, state);
            server.playSound(null, worldPosition, SoundEvents.PISTON_EXTEND, SoundSource.BLOCKS, 0.85F, 0.8F);
            return true;
        }
        return false;
    }

    void interact(ServerPlayer player, BlockState state) {
        if (!(level instanceof ServerLevel server)) return;
        if (!output.isEmpty() && remaining == 0) {
            player.getInventory().placeItemBackInInventory(output, false);
            output = ItemStack.EMPTY;
            setChanged();
            syncState(server, worldPosition, state);
            server.playSound(null, worldPosition, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.75F, 1.05F);
            return;
        }
        if (remaining > 0) {
            player.sendOverlayMessage(Component.translatable("machine.impmat.sintering_press.sintering"));
        } else if (!first.isEmpty()) {
            player.getInventory().placeItemBackInInventory(first, false);
            first = ItemStack.EMPTY;
            setChanged();
        } else {
            player.sendOverlayMessage(Component.translatable("machine.impmat.sintering_press.empty"));
        }
    }

    void tick(ServerLevel level, BlockPos pos, BlockState state) {
        if (remaining > 0) {
            remaining--;
            if ((level.getGameTime() & 7L) == 0L) {
                level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5,
                        2, 0.14, 0.06, 0.14, 0.01);
            }
            if (remaining == 0) {
                level.playSound(null, pos, SoundEvents.PISTON_CONTRACT, SoundSource.BLOCKS, 0.8F, 1.1F);
                level.sendParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 0.85, pos.getZ() + 0.5,
                        5, 0.15, 0.08, 0.15, 0.02);
                setChanged();
                syncState(level, pos, state);
            } else if ((remaining & 15) == 0) {
                setChanged();
            }
        }
    }

    private int visualStage() {
        if (output.isEmpty()) return 0;
        return remaining > 0 ? 1 : 2;
    }

    private void syncState(ServerLevel server, BlockPos pos, BlockState state) {
        int st = visualStage();
        if (state.getValue(SinteringPressBlock.STAGE) != st) {
            server.setBlock(pos, state.setValue(SinteringPressBlock.STAGE, st), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null) {
            if (!first.isEmpty()) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), first);
            if (!output.isEmpty()) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), output);
        }
        first = ItemStack.EMPTY;
        output = ItemStack.EMPTY;
        remaining = 0;
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putInt("remaining", remaining);
        if (!first.isEmpty()) out.store("first", ItemStack.CODEC, first);
        if (!output.isEmpty()) out.store("output", ItemStack.CODEC, output);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        remaining = Math.max(0, in.getIntOr("remaining", 0));
        first = in.read("first", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        output = in.read("output", ItemStack.CODEC).orElse(ItemStack.EMPTY);
    }
}
