package me.swpie.impat.foundation.block;

import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.foundation.item.GradeStacks;
import me.swpie.impat.foundation.utils.MaterialGrade;
import me.swpie.impat.sim.CableThermalSim;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Prediction;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class CopperCableEntity extends BlockEntity {
    private final CableThermalSim sim = new CableThermalSim(MaterialGrade.D.ordinal());
    private int pendingFe;
    private int pendingHops;

    public CopperCableEntity(BlockPos pos, BlockState state) {
        super(ImperfectMaterials.COPPER_CABLE_ENTITY.get(), pos, state);
    }

    public boolean isBurnedOut() {
        return sim.isBurnedOut();
    }

    public MaterialGrade grade() {
        return MaterialGrade.values()[sim.gradeIndex()];
    }

    void initGrade(MaterialGrade grade) {
        sim.setGradeIndex(grade.ordinal());
        setChanged();
    }

    void recordFlow(int fe, int hops) {
        pendingFe += fe;
        pendingHops = Math.max(pendingHops, hops);
    }

    void upgradeConductor(ServerPlayer player, ItemStack held, BlockState state) {
        if (!(level instanceof ServerLevel server)) return;
        MaterialGrade newGrade = GradeStacks.getGrade(held);
        MaterialGrade oldGrade = grade();
        if (newGrade == oldGrade && !sim.isBurnedOut()) {
            player.sendOverlayMessage(Component.translatable(
                    "machine.impmat.copper_cable.status", oldGrade.displayName(), sim.lastLoad(), sim.rating()));
            return;
        }
        held.consume(1, player);
        ItemStack reclaimed = new ItemStack(ImperfectMaterials.COPPER_INGOT.get());
        GradeStacks.setGrade(reclaimed, oldGrade);
        player.getInventory().placeItemBackInInventory(reclaimed, false, Prediction.SERVER_ONLY);

        sim.setGradeIndex(newGrade.ordinal());
        pendingFe = 0;
        pendingHops = 0;
        setChanged();
        syncState(server, worldPosition, state);
        server.playSound(null, worldPosition, SoundEvents.SMITHING_TABLE_USE, SoundSource.BLOCKS, 0.75F, 1.1F);
        player.sendOverlayMessage(Component.translatable(
                "machine.impmat.copper_cable.upgraded", newGrade.displayName(), sim.rating()));
    }

    void interact(ServerPlayer player, BlockState state) {
        if (!(level instanceof ServerLevel server)) return;
        if (sim.isBurnedOut()) {
            sim.splice();
            setChanged();
            syncState(server, worldPosition, state);
            server.playSound(null, worldPosition, SoundEvents.COPPER_PLACE, SoundSource.BLOCKS, 0.8F, 1.05F);
            player.sendOverlayMessage(Component.translatable("machine.impmat.copper_cable.spliced"));
            return;
        }
        player.sendOverlayMessage(Component.translatable(
                "machine.impmat.copper_cable.status", grade().displayName(), sim.lastLoad(), sim.rating()));
    }

    void tick(ServerLevel level, BlockPos pos, BlockState state) {
        int prevHeat = sim.heat();
        boolean prevBurned = sim.isBurnedOut();
        int prevLoad = sim.lastLoad();

        boolean tripped = sim.tick(pendingFe, pendingHops);
        pendingFe = 0;
        pendingHops = 0;

        if (sim.heat() != prevHeat || sim.isBurnedOut() != prevBurned || sim.lastLoad() != prevLoad) {
            setChanged();
        }
        syncState(level, pos, state);

        if (tripped) {
            level.sendParticles(ParticleTypes.LARGE_SMOKE,
                    pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
                    6, 0.15, 0.15, 0.15, 0.02);
            level.playSound(null, pos, ImperfectMaterials.CABLE_BURNOUT.get(), SoundSource.BLOCKS, 0.85F, 1.0F);
        } else if (sim.visualStage() == 2 && (level.getGameTime() & 3L) == 0L) {
            level.sendParticles(ParticleTypes.SMOKE,
                    pos.getX() + 0.5, pos.getY() + 0.65, pos.getZ() + 0.5,
                    2, 0.1, 0.05, 0.1, 0.01);
        }
    }

    private void syncState(ServerLevel level, BlockPos pos, BlockState state) {
        int stage = sim.visualStage();
        if (state.getValue(CopperCableBlock.HEAT) != stage) {
            level.setBlock(pos, state.setValue(CopperCableBlock.HEAT, stage), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    protected void saveAdditional(ValueOutput data) {
        super.saveAdditional(data);
        data.putInt("grade", sim.gradeIndex());
        data.putInt("heat", sim.heat());
        data.putBoolean("burned_out", sim.isBurnedOut());
        data.putInt("last_load", sim.lastLoad());
    }

    @Override
    protected void loadAdditional(ValueInput data) {
        super.loadAdditional(data);
        sim.restore(
                data.getIntOr("grade", MaterialGrade.D.ordinal()),
                data.getIntOr("heat", 0),
                data.getBooleanOr("burned_out", false),
                data.getIntOr("last_load", 0));
    }
}
