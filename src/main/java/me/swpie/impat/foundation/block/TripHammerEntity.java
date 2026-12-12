package me.swpie.impat.foundation.block;

import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.foundation.ModDataComponents;
import me.swpie.impat.foundation.item.GradeStacks;
import me.swpie.impat.foundation.utils.MaterialGrade;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

public final class TripHammerEntity extends BlockEntity {
    private static final int STRIKES = 4;
    private static final int HOT_FROM = 16;
    private static final MaterialGrade[] GRADES = MaterialGrade.values();
    private static final int STRIKE_TICKS = 6;

    private ItemStack workpiece = ItemStack.EMPTY;
    private int strikes;
    private int quality;
    private int heat;
    private int cooldown;
    private boolean hotStrike;

    public TripHammerEntity(BlockPos pos, BlockState state) {
        super(ImperfectMaterials.TRIP_HAMMER_ENTITY.get(), pos, state);
    }

    void load(ServerPlayer player, ItemStack held, boolean anvil) {
        if (!anvil) {
            message(player, "load_anvil");
            return;
        }
        if (!((TripHammerBlock) getBlockState().getBlock()).hasExtension(player.level(), worldPosition, getBlockState())) {
            message(player, "incomplete");
            return;
        }
        if (!workpiece.isEmpty()) {
            message(player, "occupied");
            return;
        }
        workpiece = held.copyWithCount(1);
        held.consume(1, player);
        strikes = quality = heat = cooldown = 0;
        hotStrike = false;
        setChanged();
        if (level instanceof ServerLevel server) {
            BlockPos bed = bedPos(getBlockState());
            server.playSound(null, bed, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.45F, 1.35F);
            if (!hasHeat(server, bed)) message(player, "needs_heat");
        }
    }

    private boolean hasIngot() {
        return workpiece.is(ImperfectMaterials.COPPER_INGOT.get());
    }

    void useAnvil(ServerPlayer player) {
        if (workpiece.isEmpty()) {
            message(player, "load_anvil");
        } else if (hasIngot() || player.isShiftKeyDown()) {
            player.getInventory().placeItemBackInInventory(workpiece, false);
            workpiece = ItemStack.EMPTY;
            strikes = quality = heat = cooldown = 0;
            hotStrike = false;
            setChanged();
        } else {
            message(player, "use_crank");
        }
    }

    void crank(ServerLevel level, ServerPlayer player) {
        if (workpiece.isEmpty() || hasIngot()) {
            message(player, workpiece.isEmpty() ? "load_anvil" : "collect_anvil");
            return;
        }
        if (!((TripHammerBlock) getBlockState().getBlock()).hasExtension(level, worldPosition, getBlockState())) {
            message(player, "incomplete");
            return;
        }
        BlockPos bed = bedPos(getBlockState());
        if (!isHot() && !hasHeat(level, bed)) {
            message(player, "needs_heat");
            return;
        }
        if (cooldown > 0) return;
        performStrike(level, bed, player);
    }

    /** Triggered by an adjacent spinning waterwheel; only strikes once the bloom is hot and ready. */
    boolean driveStroke(ServerLevel level) {
        if (workpiece.isEmpty() || hasIngot() || cooldown > 0 || !isHot()) return false;
        if (!((TripHammerBlock) getBlockState().getBlock()).hasExtension(level, worldPosition, getBlockState())) {
            return false;
        }
        performStrike(level, bedPos(getBlockState()), null);
        return true;
    }

    private void performStrike(ServerLevel level, BlockPos bed, @Nullable ServerPlayer player) {
        boolean hot = isHot();
        hotStrike = hot;
        quality += hot ? 1 : -1;
        strikes++;
        cooldown = STRIKE_TICKS;
        level.playSound(null, bed, hot ? SoundEvents.ANVIL_LAND : SoundEvents.ANVIL_HIT,
                SoundSource.BLOCKS, 0.48F, hot ? 1.38F : 0.75F);
        level.sendParticles(hot ? ParticleTypes.LAVA : ParticleTypes.SMOKE, bed.getX() + 0.5,
                bed.getY() + 0.70, bed.getZ() + 0.5, hot ? 5 : 3, 0.13, 0.05, 0.13, 0.04);
        for (Direction d : Direction.values()) {
            BlockPos adj = bed.relative(d);
            BlockState adjState = level.getBlockState(adj);
            if (adjState.is(ImperfectMaterials.PIEZO_CRYSTAL.get())) {
                PiezoCrystalBlock.triggerPulse(level, adj, adjState);
            }
        }
        if (strikes == STRIKES) {
            Float purity = workpiece.get(ModDataComponents.PURITY.get());
            MaterialGrade baseline = purity == null ? MaterialGrade.D : MaterialGrade.fromPurity(purity);
            // Finishing quality affects the usable grade; the bloom's chemical purity was measured upstream.
            int adjustment = Integer.signum(quality);
            MaterialGrade grade = GRADES[Math.clamp(baseline.ordinal() + adjustment, 0, GRADES.length - 1)];
            workpiece = new ItemStack(ImperfectMaterials.COPPER_INGOT.get());
            GradeStacks.setGrade(workpiece, grade);
        }
        if (!hot && player != null) message(player, "cold_strike");
        setChanged();
    }

    void tick(ServerLevel level, BlockPos pos, BlockState state) {
        TripHammerBlock block = (TripHammerBlock) state.getBlock();
        if (!block.hasExtension(level, pos, state)) return;

        BlockPos bed = bedPos(state);
        int stage = 0;
        boolean striking = cooldown > 0;
        boolean changed = false;
        if (!workpiece.isEmpty()) {
            if (hasIngot()) {
                stage = 5;
            } else {
                int nextHeat = hasHeat(level, bed) ? Math.min(heat + 1, HOT_FROM * 2) : Math.max(heat - 1, 0);
                if (nextHeat != heat) {
                    heat = nextHeat;
                    changed = true;
                }
                stage = isHot() ? 2 : 1;
            }
            if (cooldown > 0) {
                cooldown--;
                changed = true;
            }
        }
        if (changed) setChanged();

        int renderedStage = striking && stage != 0 ? (hotStrike ? 4 : 3) : stage;
        if (state.getValue(TripHammerBlock.STAGE) != renderedStage) {
            level.setBlock(pos, state.setValue(TripHammerBlock.STAGE, renderedStage), Block.UPDATE_CLIENTS);
        }
        BlockState bedState = level.getBlockState(bed);
        if (bedState.getValue(TripHammerBlock.STAGE) != renderedStage) {
            level.setBlock(bed, bedState.setValue(TripHammerBlock.STAGE, renderedStage), Block.UPDATE_CLIENTS);
        }
    }

    private boolean isHot() {
        return heat >= HOT_FROM;
    }

    private BlockPos bedPos(BlockState state) {
        return worldPosition.relative(state.getValue(TripHammerBlock.FACING).getOpposite());
    }

    private static boolean hasHeat(ServerLevel level, BlockPos bed) {
        for (Direction direction : Direction.values()) {
            if (CampfireBlock.isLitCampfire(level.getBlockState(bed.relative(direction)))) return true;
        }
        return false;
    }

    private static void message(ServerPlayer player, String key, Object... arguments) {
        player.sendOverlayMessage(Component.translatable("machine.impmat.hammer." + key, arguments));
    }

    @Override
    protected void saveAdditional(ValueOutput data) {
        super.saveAdditional(data);
        data.store("workpiece", ItemStack.OPTIONAL_CODEC, workpiece);
        data.putInt("strikes", strikes);
        data.putInt("quality", quality);
        data.putInt("heat", heat);
        data.putInt("cooldown", cooldown);
        data.putBoolean("hot_strike", hotStrike);
    }

    @Override
    protected void loadAdditional(ValueInput data) {
        super.loadAdditional(data);
        workpiece = data.read("workpiece", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        strikes = Math.clamp(data.getIntOr("strikes", 0), 0, STRIKES);
        quality = Math.clamp(data.getIntOr("quality", 0), -strikes, strikes);
        heat = Math.clamp(data.getIntOr("heat", 0), 0, HOT_FROM * 2);
        cooldown = Math.clamp(data.getIntOr("cooldown", 0), 0, STRIKE_TICKS);
        hotStrike = data.getBooleanOr("hot_strike", false);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server) {
            Block.popResource(server, pos, workpiece);
            workpiece = ItemStack.EMPTY;
        }
    }
}
