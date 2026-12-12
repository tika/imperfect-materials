package me.swpie.impat.foundation.block;

import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.sim.WaterPumpSim;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

public final class WaterPumpEntity extends BlockEntity {
    private final WaterPumpSim sim = new WaterPumpSim();
    private ItemStack gasket = ItemStack.EMPTY;

    public WaterPumpEntity(BlockPos pos, BlockState state) {
        super(ImperfectMaterials.WATER_PUMP_ENTITY.get(), pos, state);
    }

    public WaterPumpSim sim() {
        return sim;
    }

    void fitGasket(ServerPlayer player, ItemStack held, BlockState state) {
        if (!(level instanceof ServerLevel server)) return;
        if (!gasket.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("machine.impmat.water_pump.sealed"));
            return;
        }
        gasket = held.copyWithCount(1);
        held.consume(1, player);
        sim.setSealed(true);
        setChanged();
        syncState(server, worldPosition, state);
        server.playSound(null, worldPosition, ImperfectMaterials.GASKET_SEAL.get(), SoundSource.BLOCKS, 0.85F, 1.0F);
        player.sendOverlayMessage(Component.translatable("machine.impmat.water_pump.gasket_fitted"));
    }

    void interact(ServerPlayer player, BlockState state) {
        if (!(level instanceof ServerLevel server)) return;
        if (player.isShiftKeyDown() && !gasket.isEmpty()) {
            ItemStack removed = gasket;
            gasket = ItemStack.EMPTY;
            sim.setSealed(false);
            setChanged();
            syncState(server, worldPosition, state);
            player.getInventory().placeItemBackInInventory(removed, false);
            server.playSound(null, worldPosition, SoundEvents.ITEM_FRAME_REMOVE_ITEM, SoundSource.BLOCKS, 0.8F, 0.95F);
            return;
        }
        String key;
        if (!sim.isSealed()) {
            key = sim.isLeaking() ? "machine.impmat.water_pump.leaking" : "machine.impmat.water_pump.needs_gasket";
        } else {
            key = sim.isRunning() ? "machine.impmat.water_pump.running" : "machine.impmat.water_pump.sealed";
        }
        player.sendOverlayMessage(Component.translatable(key));
    }

    void tick(ServerLevel level, BlockPos pos, BlockState state) {
        int prevTicks = sim.activeTicks();
        boolean prevLeaking = sim.isLeaking();
        boolean prevRunning = sim.isRunning();
        sim.tick();
        if (sim.activeTicks() != prevTicks || sim.isLeaking() != prevLeaking || sim.isRunning() != prevRunning) {
            setChanged();
        }
        syncState(level, pos, state);
    }

    /** Called by an adjacent spinning {@link WaterwheelEntity} on each cam stroke. */
    void driveStroke(ServerLevel level) {
        BlockState state = getBlockState();
        if (!state.is(ImperfectMaterials.WATER_PUMP.get())) return;
        Direction facing = state.getValue(WaterPumpBlock.FACING);
        boolean hasIntake = hasWaterIntake(level, worldPosition, facing);
        BlockPos dischargePos = worldPosition.above();
        BlockState aboveState = level.getBlockState(dischargePos);
        boolean tankAbove = level.getBlockEntity(dischargePos) instanceof FluidTankEntity tank
                && tank.waterAmount() + 1000 <= FluidTankEntity.CAPACITY_MB;
        boolean canDischarge = tankAbove || aboveState.isAir();

        WaterPumpSim.Outcome outcome = sim.driveStroke(hasIntake, canDischarge);
        setChanged();
        syncState(level, worldPosition, state);

        if (outcome == WaterPumpSim.Outcome.LEAKED) {
            level.sendParticles(ParticleTypes.SPLASH,
                    worldPosition.getX() + 0.5, worldPosition.getY() + 0.65, worldPosition.getZ() + 0.5,
                    6, 0.35, 0.1, 0.35, 0.02);
            level.playSound(null, worldPosition, ImperfectMaterials.PUMP_LEAK.get(), SoundSource.BLOCKS, 0.8F, 1.0F);
        } else if (outcome == WaterPumpSim.Outcome.PUMPED) {
            if (level.getBlockEntity(dischargePos) instanceof FluidTankEntity tank) {
                tank.insertWater(1000);
            } else {
                level.setBlock(dischargePos, Blocks.WATER.defaultBlockState(), Block.UPDATE_ALL);
            }
            level.sendParticles(ParticleTypes.SPLASH,
                    dischargePos.getX() + 0.5, dischargePos.getY() + 0.25, dischargePos.getZ() + 0.5,
                    8, 0.2, 0.1, 0.2, 0.05);
            level.playSound(null, dischargePos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.7F, 1.15F);
        }
    }

    private void syncState(ServerLevel level, BlockPos pos, BlockState state) {
        boolean sealed = sim.isSealed();
        boolean leaking = sim.isLeaking();
        if (state.getValue(WaterPumpBlock.SEALED) != sealed || state.getValue(WaterPumpBlock.LEAKING) != leaking) {
            level.setBlock(pos, state.setValue(WaterPumpBlock.SEALED, sealed).setValue(WaterPumpBlock.LEAKING, leaking),
                    Block.UPDATE_CLIENTS);
        }
    }

    private static boolean hasWaterIntake(ServerLevel level, BlockPos pos, Direction facing) {
        return level.getFluidState(pos.below()).is(FluidTags.WATER)
                || level.getFluidState(pos.relative(facing.getOpposite())).is(FluidTags.WATER);
    }

    @Override
    protected void saveAdditional(ValueOutput data) {
        super.saveAdditional(data);
        data.store("gasket", ItemStack.OPTIONAL_CODEC, gasket);
        data.putBoolean("leaking", sim.isLeaking());
        data.putBoolean("running", sim.isRunning());
        data.putInt("active_ticks", sim.activeTicks());
    }

    @Override
    protected void loadAdditional(ValueInput data) {
        super.loadAdditional(data);
        gasket = data.read("gasket", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        sim.restore(!gasket.isEmpty(),
                data.getBooleanOr("leaking", false),
                data.getBooleanOr("running", false),
                data.getIntOr("active_ticks", 0));
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server && !gasket.isEmpty()) {
            Block.popResource(server, pos, gasket);
            gasket = ItemStack.EMPTY;
        }
    }
}
