package me.swpie.impat.foundation.block;

import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.foundation.fluid.ModFluids;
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
 * CVD Vacuum Chamber entity:
 * 1. Charge with Hydrogen Bottle (returns Gas Bottle) + Liquid Naphtha Bucket (returns Bucket).
 * 2. Insert substrate: Quartz Crystal Seed -> Lab-Grown Diamond; Coal Coke -> 2x Graphene Sheet!
 */
public final class CvdChamberEntity extends BlockEntity {
    private static final int PROCESS_TICKS = 80;

    private boolean hasHydrogen;
    private boolean hasNaphtha;
    private ItemStack output = ItemStack.EMPTY;
    private int remaining;

    public CvdChamberEntity(BlockPos pos, BlockState state) {
        super(ImperfectMaterials.CVD_CHAMBER_ENTITY.get(), pos, state);
    }

    boolean useItem(ServerPlayer player, ItemStack held, BlockState state) {
        if (!(level instanceof ServerLevel server) || !output.isEmpty()) return false;

        if (!hasHydrogen && held.is(ImperfectMaterials.HYDROGEN_BOTTLE.get())) {
            held.consume(1, player);
            player.getInventory().placeItemBackInInventory(new ItemStack(ImperfectMaterials.GAS_BOTTLE.get()), false);
            hasHydrogen = true;
            setChanged();
            server.playSound(null, worldPosition, ImperfectMaterials.GAS_CAPTURE.get(), SoundSource.BLOCKS, 0.75F, 1.2F);
            player.sendOverlayMessage(Component.translatable("machine.impmat.cvd.charged_h2"));
            return true;
        }

        if (!hasNaphtha && held.is(ModFluids.NAPHTHA_BUCKET.get())) {
            held.consume(1, player);
            player.getInventory().placeItemBackInInventory(new ItemStack(Items.BUCKET), false);
            hasNaphtha = true;
            setChanged();
            server.playSound(null, worldPosition, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.75F, 1.15F);
            player.sendOverlayMessage(Component.translatable("machine.impmat.cvd.charged_naphtha"));
            return true;
        }

        if (hasHydrogen && hasNaphtha) {
            ItemStack prod = ItemStack.EMPTY;
            if (held.is(ImperfectMaterials.CRYSTAL_SEED.get())) {
                prod = new ItemStack(Items.DIAMOND, 1);
            } else if (held.is(ImperfectMaterials.COAL_COKE.get())) {
                prod = new ItemStack(ImperfectMaterials.GRAPHENE_SHEET.get(), 2);
            }
            if (!prod.isEmpty()) {
                held.consume(1, player);
                output = prod;
                remaining = PROCESS_TICKS;
                setChanged();
                syncState(server, worldPosition, state);
                server.playSound(null, worldPosition, ImperfectMaterials.HYDROGEN_POP.get(), SoundSource.BLOCKS, 0.75F, 1.3F);
                return true;
            }
        }
        return false;
    }

    void interact(ServerPlayer player, BlockState state) {
        if (!(level instanceof ServerLevel server)) return;
        if (!output.isEmpty() && remaining == 0) {
            player.getInventory().placeItemBackInInventory(output, false);
            output = ItemStack.EMPTY;
            hasHydrogen = false;
            hasNaphtha = false;
            setChanged();
            syncState(server, worldPosition, state);
            server.playSound(null, worldPosition, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.75F, 1.1F);
            return;
        }
        if (remaining > 0) {
            player.sendOverlayMessage(Component.translatable("machine.impmat.cvd.depositing"));
        } else {
            player.sendOverlayMessage(Component.translatable("machine.impmat.cvd.status",
                    hasHydrogen ? "H₂ ✓" : "H₂ ✗", hasNaphtha ? "Naphtha ✓" : "Naphtha ✗"));
        }
    }

    void tick(ServerLevel level, BlockPos pos, BlockState state) {
        if (remaining > 0) {
            remaining--;
            if ((level.getGameTime() & 7L) == 0L) {
                level.sendParticles(ParticleTypes.ELECTRIC_SPARK, pos.getX() + 0.5, pos.getY() + 0.65, pos.getZ() + 0.5,
                        3, 0.25, 0.2, 0.25, 0.03);
            }
            if (remaining == 0) {
                level.playSound(null, pos, ImperfectMaterials.PIEZO_CHIME.get(), SoundSource.BLOCKS, 0.8F, 1.35F);
                level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5,
                        8, 0.2, 0.15, 0.2, 0.03);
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
        if (state.getValue(CvdChamberBlock.STAGE) != st) {
            server.setBlock(pos, state.setValue(CvdChamberBlock.STAGE, st), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !output.isEmpty()) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), output);
        }
        output = ItemStack.EMPTY;
        hasHydrogen = false;
        hasNaphtha = false;
        remaining = 0;
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putBoolean("h2", hasHydrogen);
        out.putBoolean("naphtha", hasNaphtha);
        out.putInt("remaining", remaining);
        if (!output.isEmpty()) out.store("output", ItemStack.CODEC, output);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        hasHydrogen = in.getBooleanOr("h2", false);
        hasNaphtha = in.getBooleanOr("naphtha", false);
        remaining = Math.max(0, in.getIntOr("remaining", 0));
        output = in.read("output", ItemStack.CODEC).orElse(ItemStack.EMPTY);
    }
}
