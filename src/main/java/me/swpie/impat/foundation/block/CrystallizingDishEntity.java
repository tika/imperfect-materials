package me.swpie.impat.foundation.block;

import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.foundation.item.GradeStacks;
import me.swpie.impat.foundation.utils.MaterialGrade;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Slow evaporative crystallization dish:
 * 1. Add Sulfuric Acid (returns empty Gas Bottle).
 * 2. Seed with Roasted Copper Dust (grows 1x Refined Copper Ingot) or Quartz Crystal Seed (grows 3x Crystal Seeds!).
 */
public final class CrystallizingDishEntity extends BlockEntity {
    private static final int GROW_TICKS = 80;

    private boolean hasAcid;
    private ItemStack output = ItemStack.EMPTY;
    private int remaining;

    public CrystallizingDishEntity(BlockPos pos, BlockState state) {
        super(ImperfectMaterials.CRYSTALLIZING_DISH_ENTITY.get(), pos, state);
    }

    boolean useItem(ServerPlayer player, ItemStack held, BlockState state) {
        if (!(level instanceof ServerLevel server)) return false;

        if (!hasAcid && output.isEmpty() && held.is(ImperfectMaterials.SULFURIC_ACID.get())) {
            held.consume(1, player);
            player.getInventory().placeItemBackInInventory(new ItemStack(ImperfectMaterials.GAS_BOTTLE.get()), false);
            hasAcid = true;
            setChanged();
            syncState(server, worldPosition, state);
            server.playSound(null, worldPosition, ImperfectMaterials.ACID_BUBBLE.get(), SoundSource.BLOCKS, 0.7F, 1.1F);
            player.sendOverlayMessage(Component.translatable("machine.impmat.crystallizing_dish.acid_added"));
            return true;
        }

        if (hasAcid && output.isEmpty()) {
            ItemStack grown = ItemStack.EMPTY;
            if (held.is(ImperfectMaterials.ROASTED_COPPER_DUST.get())) {
                grown = new ItemStack(ImperfectMaterials.COPPER_INGOT.get(), 1);
                GradeStacks.setGrade(grown, MaterialGrade.A);
            } else if (held.is(ImperfectMaterials.CRYSTAL_SEED.get())) {
                grown = new ItemStack(ImperfectMaterials.CRYSTAL_SEED.get(), 3);
            }
            if (!grown.isEmpty()) {
                held.consume(1, player);
                output = grown;
                remaining = GROW_TICKS;
                setChanged();
                syncState(server, worldPosition, state);
                server.playSound(null, worldPosition, SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.BLOCKS, 0.7F, 1.1F);
                player.sendOverlayMessage(Component.translatable("machine.impmat.crystallizing_dish.growing"));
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
            hasAcid = false;
            setChanged();
            syncState(server, worldPosition, state);
            server.playSound(null, worldPosition, SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.BLOCKS, 0.75F, 1.2F);
            return;
        }
        if (remaining > 0) {
            String issue = environmentIssue(server, worldPosition);
            player.sendOverlayMessage(Component.translatable(
                    issue != null ? issue : "machine.impmat.crystallizing_dish.growing"));
        } else if (hasAcid) {
            player.sendOverlayMessage(Component.translatable("machine.impmat.crystallizing_dish.acid_added"));
        } else {
            player.sendOverlayMessage(Component.translatable("machine.impmat.crystallizing_dish.empty"));
        }
    }

    private @org.jspecify.annotations.Nullable String environmentIssue(ServerLevel level, BlockPos pos) {
        if (level.canSeeSky(pos)) {
            return "machine.impmat.crystallizing_dish.needs_roof";
        }
        if (level.getMaxLocalRawBrightness(pos) < 10) {
            return "machine.impmat.crystallizing_dish.needs_light";
        }
        // Pounding Trip Hammers within 3 blocks disturb crystal nucleation unless isolated on a Dilatant Pad!
        if (!level.getBlockState(pos.below()).is(ImperfectMaterials.DILATANT_PAD.get())
                && hasActiveTripHammerNearby(level, pos)) {
            return "machine.impmat.crystallizing_dish.vibration";
        }
        return null;
    }

    private boolean hasActiveTripHammerNearby(ServerLevel level, BlockPos pos) {
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-3, -1, -3), pos.offset(3, 1, 3))) {
            BlockState st = level.getBlockState(p);
            if (st.is(ImperfectMaterials.TRIP_HAMMER.get()) && st.getValue(TripHammerBlock.STAGE) >= 2) {
                return true;
            }
        }
        return false;
    }

    private boolean hasWorkshopLampNearby(ServerLevel level, BlockPos pos) {
        for (BlockPos p : BlockPos.betweenClosed(pos.offset(-2, -1, -2), pos.offset(2, 2, 2))) {
            BlockState st = level.getBlockState(p);
            if (st.is(ImperfectMaterials.WORKSHOP_LAMP.get()) && st.getValue(WorkshopLampBlock.LIT)) {
                return true;
            }
        }
        return false;
    }

    void tick(ServerLevel level, BlockPos pos, BlockState state) {
        if (remaining > 0) {
            String issue = environmentIssue(level, pos);
            if (issue != null) {
                // Show environmental disturbance visually in-world (no text wall required!)
                if ((level.getGameTime() % 20L) == 0L) {
                    if (issue.endsWith("vibration")) {
                        level.sendParticles(ParticleTypes.CRIT, pos.getX() + 0.5, pos.getY() + 0.35, pos.getZ() + 0.5,
                                4, 0.18, 0.08, 0.18, 0.05);
                        level.playSound(null, pos, SoundEvents.GLASS_HIT, SoundSource.BLOCKS, 0.35F, 1.6F);
                    } else if (issue.endsWith("needs_roof")) {
                        level.sendParticles(ParticleTypes.ASH, pos.getX() + 0.5, pos.getY() + 0.55, pos.getZ() + 0.5,
                                5, 0.18, 0.15, 0.18, 0.01);
                    } else {
                        level.sendParticles(ParticleTypes.SMOKE, pos.getX() + 0.5, pos.getY() + 0.35, pos.getZ() + 0.5,
                                2, 0.12, 0.05, 0.12, 0.01);
                    }
                }
                return;
            }
            if ((level.getGameTime() % 20L) == 0L) {
                level.sendParticles(ParticleTypes.WAX_ON, pos.getX() + 0.5, pos.getY() + 0.35, pos.getZ() + 0.5,
                        1, 0.12, 0.05, 0.12, 0.01);
            }
            int step = hasWorkshopLampNearby(level, pos) ? 2 : 1;
            remaining = Math.max(0, remaining - step);
            if (remaining == 0) {
                if (output.is(ImperfectMaterials.COPPER_INGOT.get()) && hasWorkshopLampNearby(level, pos)) {
                    GradeStacks.setGrade(output, MaterialGrade.S);
                }
                level.playSound(null, pos, ImperfectMaterials.PIEZO_CHIME.get(), SoundSource.BLOCKS, 0.65F, 1.25F);
                level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.4, pos.getZ() + 0.5,
                        6, 0.18, 0.12, 0.18, 0.02);
                setChanged();
                syncState(level, pos, state);
            } else if ((remaining & 15) == 0) {
                setChanged();
            }
        }
    }

    private int visualStage() {
        if (!output.isEmpty() && remaining == 0) return 2;
        return hasAcid ? 1 : 0;
    }

    private void syncState(ServerLevel server, BlockPos pos, BlockState state) {
        int st = visualStage();
        if (state.getValue(CrystallizingDishBlock.STAGE) != st) {
            server.setBlock(pos, state.setValue(CrystallizingDishBlock.STAGE, st), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !output.isEmpty()) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), output);
        }
        output = ItemStack.EMPTY;
        hasAcid = false;
        remaining = 0;
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putBoolean("acid", hasAcid);
        out.putInt("remaining", remaining);
        if (!output.isEmpty()) out.store("output", ItemStack.CODEC, output);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        hasAcid = in.getBooleanOr("acid", false);
        remaining = Math.max(0, in.getIntOr("remaining", 0));
        output = in.read("output", ItemStack.CODEC).orElse(ItemStack.EMPTY);
    }
}
