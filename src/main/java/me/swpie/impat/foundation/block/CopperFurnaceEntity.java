package me.swpie.impat.foundation.block;

import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.foundation.ModDataComponents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class CopperFurnaceEntity extends BlockEntity {
    private static final int ROAST_TICKS = 200;
    private static final int BLOOM_TICKS = 320;
    private static final int DRAFT_TICKS = 50;

    private ItemStack charge = ItemStack.EMPTY;
    private ItemStack output = ItemStack.EMPTY;
    private int remainingTicks;
    private int draftTicks;

    public CopperFurnaceEntity(BlockPos pos, BlockState state) {
        super(ImperfectMaterials.COPPER_FURNACE.get(), pos, state);
    }

    static boolean accepts(ItemStack stack, BlockState state) {
        if (CopperFurnaceBlock.isRoaster(state)) {
            return stack.is(ImperfectMaterials.RAW_CHALCOPYRITE.get());
        }
        return stack.is(ImperfectMaterials.ROASTED_COPPER_DUST.get())
                || stack.is(ImperfectMaterials.RAW_MALACHITE.get())
                || stack.is(ImperfectMaterials.RAW_NATIVE_COPPER.get())
                || stack.is(ImperfectMaterials.RAW_CHALCOPYRITE.get());
    }

    static boolean isFuel(ItemStack stack, BlockState state) {
        return stack.is(Items.CHARCOAL) || (CopperFurnaceBlock.isRoaster(state) && stack.is(Items.COAL));
    }

    void loadOrFire(ServerPlayer player, ItemStack held, BlockState state) {
        if (!output.isEmpty() || remainingTicks > 0) {
            showStatus(player, state);
        } else if (isFuel(held, state)) {
            if (charge.isEmpty()) {
                showStatus(player, state);
                return;
            }
            held.consume(1, player);
            remainingTicks = duration(state);
            setChanged();
            if (level instanceof ServerLevel server) {
                server.setBlock(worldPosition, state.setValue(CopperFurnaceBlock.LIT, true), Block.UPDATE_ALL);
                server.playSound(null, worldPosition, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 0.7F, 0.85F);
            }
        } else if (charge.isEmpty()) {
            charge = held.copyWithCount(1);
            held.consume(1, player);
            setChanged();
            if (level instanceof ServerLevel server) {
                server.playSound(null, worldPosition, SoundEvents.DECORATED_POT_INSERT, SoundSource.BLOCKS, 0.7F, 0.85F);
            }
            showStatus(player, state);
        } else {
            showStatus(player, state);
        }
    }

    void inspectOrCollect(ServerPlayer player, BlockState state, boolean atBase) {
        if (!output.isEmpty() && atBase) {
            player.getInventory().placeItemBackInInventory(output, Prediction.SERVER_ONLY);
            output = ItemStack.EMPTY;
            setChanged();
            if (level instanceof ServerLevel server) {
                server.setBlock(worldPosition, state.setValue(CopperFurnaceBlock.READY, false), Block.UPDATE_CLIENTS);
            }
        } else if (atBase && player.isShiftKeyDown() && remainingTicks > 0 && !CopperFurnaceBlock.isRoaster(state)) {
            if (draftTicks == 0 && level instanceof ServerLevel server) {
                draftTicks = DRAFT_TICKS;
                setChanged();
                server.playSound(null, worldPosition, ImperfectMaterials.BLOOMERY_DRAFT.get(),
                        SoundSource.BLOCKS, 0.8F, 1.2F);
                server.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, worldPosition.getX() + 0.5,
                        worldPosition.getY() + 2.04, worldPosition.getZ() + 0.5, 3, 0.1, 0.05, 0.1, 0.04);
            }
        } else if (player.isShiftKeyDown() && remainingTicks == 0 && !charge.isEmpty()) {
            player.getInventory().placeItemBackInInventory(charge, Prediction.SERVER_ONLY);
            charge = ItemStack.EMPTY;
            setChanged();
        } else {
            showStatus(player, state);
        }
    }

    private void showStatus(ServerPlayer player, BlockState state) {
        if (!output.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("machine.impmat.ready", output.getHoverName()));
        } else if (remainingTicks > 0) {
            int percent = (duration(state) - remainingTicks) * 100 / duration(state);
            player.sendOverlayMessage(Component.translatable(
                    CopperFurnaceBlock.isRoaster(state) ? "machine.impmat.roasting" : "machine.impmat.reducing", percent));
        } else if (!charge.isEmpty()) {
            player.sendOverlayMessage(Component.translatable(CopperFurnaceBlock.isRoaster(state)
                    ? "machine.impmat.roaster_fuel" : "machine.impmat.bloomery_fuel"));
        } else {
            player.sendOverlayMessage(Component.translatable(CopperFurnaceBlock.isRoaster(state)
                    ? "machine.impmat.roaster_feed" : "machine.impmat.bloomery_feed"));
        }
    }

    void tick(ServerLevel server, BlockPos pos, BlockState state) {
        if (remainingTicks == 0) {
            // Derive the visible output from the saved inventory, including worlds made before READY existed.
            boolean ready = !output.isEmpty();
            if (state.getValue(CopperFurnaceBlock.LIT) || state.getValue(CopperFurnaceBlock.READY) != ready) {
                server.setBlock(pos, state.setValue(CopperFurnaceBlock.LIT, false)
                        .setValue(CopperFurnaceBlock.READY, ready), Block.UPDATE_ALL);
            }
            return;
        }
        if (!((CopperFurnaceBlock) state.getBlock()).hasExtension(server, pos, state)) {
            return;
        }
        int work = draftTicks > 0 && !CopperFurnaceBlock.isRoaster(state) ? 2 : 1;
        if (draftTicks > 0) draftTicks--;
        remainingTicks = Math.max(0, remainingTicks - work);
        if (remainingTicks == 0) {
            output = processCharge(state);
            draftTicks = 0;
            charge = ItemStack.EMPTY;
            server.setBlock(pos, state.setValue(CopperFurnaceBlock.LIT, false)
                    .setValue(CopperFurnaceBlock.READY, true), Block.UPDATE_ALL);
            server.playSound(null, pos, ImperfectMaterials.BATCH_READY.get(), SoundSource.BLOCKS, 0.8F, 1.0F);
            server.sendParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + (CopperFurnaceBlock.isRoaster(state) ? 1.03 : 2.03), pos.getZ() + 0.5,
                    6, 0.14, 0.10, 0.14, 0.025);
        }
        setChanged();
    }

    private ItemStack processCharge(BlockState state) {
        if (CopperFurnaceBlock.isRoaster(state)) {
            ItemStack roasted = new ItemStack(ImperfectMaterials.ROASTED_COPPER_DUST.get());
            Float measured = charge.get(ModDataComponents.PURITY.get());
            if (measured != null) {
                roasted.set(ModDataComponents.PURITY.get(), measured);
            }
            return roasted;
        }

        float purity = charge.getOrDefault(ModDataComponents.PURITY.get(), nominalPurity());
        // Direct sulfide firing trades a shorter process for a lower grade.
        if (charge.is(ImperfectMaterials.RAW_CHALCOPYRITE.get())) {
            purity = Math.max(0.0F, purity - 0.15F);
        }
        ItemStack bloom = new ItemStack(ImperfectMaterials.COPPER_BLOOM.get());
        bloom.set(ModDataComponents.PURITY.get(), purity);
        return bloom;
    }

    private float nominalPurity() {
        if (charge.is(ImperfectMaterials.RAW_MALACHITE.get())) return 0.55F;
        if (charge.is(ImperfectMaterials.RAW_NATIVE_COPPER.get())) return 0.98F;
        return 0.88F;
    }

    private static int duration(BlockState state) {
        return CopperFurnaceBlock.isRoaster(state) ? ROAST_TICKS : BLOOM_TICKS;
    }

    @Override
    protected void saveAdditional(ValueOutput data) {
        super.saveAdditional(data);
        data.store("charge", ItemStack.OPTIONAL_CODEC, charge);
        data.store("output", ItemStack.OPTIONAL_CODEC, output);
        data.putInt("remaining_ticks", remainingTicks);
        data.putInt("draft_ticks", draftTicks);
    }

    @Override
    protected void loadAdditional(ValueInput data) {
        super.loadAdditional(data);
        charge = data.read("charge", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        output = data.read("output", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        remainingTicks = charge.isEmpty() || !output.isEmpty() ? 0
                : Math.clamp(data.getIntOr("remaining_ticks", 0), 0, duration(getBlockState()));
        draftTicks = remainingTicks > 0 ? Math.clamp(data.getIntOr("draft_ticks", 0), 0, DRAFT_TICKS) : 0;
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server) {
            Block.popResource(server, pos, charge);
            Block.popResource(server, pos, output);
            charge = ItemStack.EMPTY;
            output = ItemStack.EMPTY;
        }
    }
}
