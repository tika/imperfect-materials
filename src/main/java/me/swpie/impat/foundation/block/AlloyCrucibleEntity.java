package me.swpie.impat.foundation.block;

import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.foundation.item.GradeStacks;
import me.swpie.impat.foundation.utils.MaterialGrade;
import me.swpie.impat.foundation.utils.ThermalColors;
import me.swpie.impat.sim.CrucibleSim;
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

import java.util.ArrayList;
import java.util.List;

/**
 * Server-side entity for {@link AlloyCrucibleBlock}, delegating all thermal, phase, volatility,
 * lining-stress, alloying, and vulcanization rules to {@link CrucibleSim}.
 */
public final class AlloyCrucibleEntity extends BlockEntity {
    private static final int MAX_INPUTS = 4;
    private static final int FUEL_PER_CHARCOAL = 260;

    private final CrucibleSim sim = new CrucibleSim(CrucibleSim.Lining.CLAY);
    private final List<ItemStack> inputs = new ArrayList<>();
    private ItemStack output = ItemStack.EMPTY;

    public AlloyCrucibleEntity(BlockPos pos, BlockState state) {
        super(ImperfectMaterials.ALLOY_CRUCIBLE_ENTITY.get(), pos, state);
        sim.setAtmosphere(CrucibleSim.Atmosphere.REDUCING);
        sim.setDraft(CrucibleSim.Draft.BELLOWS);
    }

    boolean useItem(ServerPlayer player, ItemStack held, BlockState state) {
        if (!(level instanceof ServerLevel server)) return false;

        // Upgrade or repair lining with Firebrick (1600 C max) or Clay Crucible (repairs clay)
        if (held.is(ImperfectMaterials.FIREBRICK.get())) {
            if (sim.lining() == CrucibleSim.Lining.FIREBRICK && !sim.isLiningCracked()) {
                player.sendOverlayMessage(Component.translatable("machine.impmat.crucible.already_firebrick"));
                return true;
            }
            held.consume(1, player);
            sim.replaceLining(CrucibleSim.Lining.FIREBRICK);
            setChanged();
            syncState(server, worldPosition, state);
            server.playSound(null, worldPosition, SoundEvents.STONE_PLACE, SoundSource.BLOCKS, 0.85F, 1.0F);
            player.sendOverlayMessage(Component.translatable("machine.impmat.crucible.firebrick_installed"));
            return true;
        }
        if (held.is(ImperfectMaterials.CLAY_CRUCIBLE.get()) && sim.isLiningCracked()) {
            held.consume(1, player);
            sim.replaceLining(CrucibleSim.Lining.CLAY);
            setChanged();
            syncState(server, worldPosition, state);
            server.playSound(null, worldPosition, SoundEvents.MUD_BRICKS_PLACE, SoundSource.BLOCKS, 0.85F, 1.0F);
            player.sendOverlayMessage(Component.translatable("machine.impmat.crucible.clay_repaired"));
            return true;
        }

        if (sim.isLiningCracked()) {
            player.sendOverlayMessage(Component.translatable("machine.impmat.crucible.cracked"));
            return true;
        }
        if (!output.isEmpty()) {
            return false;
        }

        // Hydrogen gas flare: injects a clean +400 C oxy-hydrogen heat spike into a burning crucible!
        if (held.is(ImperfectMaterials.HYDROGEN_BOTTLE.get())) {
            held.consume(1, player);
            player.getInventory().placeItemBackInInventory(new ItemStack(ImperfectMaterials.GAS_BOTTLE.get()), false);
            int boosted = Math.min(CrucibleSim.MAX_TEMP, sim.temperature() + 400);
            sim.restore(sim.lining(), sim.atmosphere(), sim.draft(), sim.isSealed(),
                    boosted, Math.max(sim.fuelTicks(), 80), sim.liningStress(), sim.isLiningCracked());
            setChanged();
            syncState(server, worldPosition, state);
            server.playSound(null, worldPosition, ImperfectMaterials.HYDROGEN_POP.get(), SoundSource.BLOCKS, 0.9F, 1.0F);
            server.sendParticles(ParticleTypes.SOUL_FIRE_FLAME,
                    worldPosition.getX() + 0.5, worldPosition.getY() + 0.95, worldPosition.getZ() + 0.5,
                    14, 0.18, 0.25, 0.18, 0.05);
            player.sendOverlayMessage(Component.translatable(
                    "machine.impmat.crucible.hydrogen_boost", ThermalColors.format(boosted)));
            return true;
        }

        // Fuel with Charcoal or Coal
        if (held.is(Items.CHARCOAL) || held.is(Items.COAL)) {
            if (inputs.isEmpty()) {
                player.sendOverlayMessage(Component.translatable("machine.impmat.crucible.empty"));
                return true;
            }
            held.consume(1, player);
            // Vulcanization uses gentle NORMAL draft (or stops at 220 C), metal alloying uses BELLOWS draft
            boolean isRubber = hasRubberRecipe();
            sim.setAtmosphere(isRubber ? CrucibleSim.Atmosphere.OXIDIZING : CrucibleSim.Atmosphere.REDUCING);
            sim.setDraft(isRubber ? CrucibleSim.Draft.NORMAL : CrucibleSim.Draft.BELLOWS);
            sim.addFuel(FUEL_PER_CHARCOAL);
            setChanged();
            syncState(server, worldPosition, state);
            server.playSound(null, worldPosition, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 0.8F, 1.0F);
            player.sendOverlayMessage(Component.translatable("machine.impmat.crucible.firing"));
            return true;
        }

        // Load crucible reactants (Copper, Tin, Zinc, Raw Latex, Sulfur)
        if (isReactant(held)) {
            if (sim.isBurning()) {
                player.sendOverlayMessage(Component.translatable("machine.impmat.crucible.busy"));
                return true;
            }
            if (inputs.size() >= MAX_INPUTS) {
                player.sendOverlayMessage(Component.translatable("machine.impmat.crucible.full"));
                return true;
            }
            inputs.add(held.copyWithCount(1));
            held.consume(1, player);
            setChanged();
            syncState(server, worldPosition, state);
            server.playSound(null, worldPosition, SoundEvents.DECORATED_POT_INSERT, SoundSource.BLOCKS, 0.7F, 1.05F);
            player.sendOverlayMessage(Component.translatable("machine.impmat.crucible.loaded", inputs.size(), MAX_INPUTS));
            return true;
        }
        return false;
    }

    void interact(ServerPlayer player, BlockState state) {
        if (!(level instanceof ServerLevel server)) return;

        // Collect finished output first
        if (!output.isEmpty()) {
            player.getInventory().placeItemBackInInventory(output, false);
            output = ItemStack.EMPTY;
            setChanged();
            syncState(server, worldPosition, state);
            server.playSound(null, worldPosition, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.7F, 1.0F);
            return;
        }

        // Sneak-right-click toggles the cast-iron sealing lid (crucial for Brass vs. Zinc vaporization!)
        if (player.isShiftKeyDown()) {
            sim.setSealed(!sim.isSealed());
            setChanged();
            syncState(server, worldPosition, state);
            server.playSound(null, worldPosition, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 0.7F, sim.isSealed() ? 0.9F : 1.15F);
            player.sendOverlayMessage(Component.translatable(
                    sim.isSealed() ? "machine.impmat.crucible.sealed" : "machine.impmat.crucible.opened"));
            return;
        }

        // Empty-hand click when idle & unloaded -> unload last item; otherwise give sensory heat hint
        if (!sim.isBurning() && !inputs.isEmpty()) {
            ItemStack last = inputs.remove(inputs.size() - 1);
            player.getInventory().placeItemBackInInventory(last, false);
            setChanged();
            syncState(server, worldPosition, state);
            return;
        }

        if (sim.isLiningCracked()) {
            player.sendOverlayMessage(Component.translatable("machine.impmat.crucible.cracked"));
        } else if (sim.isBurning()) {
            String glowKey = sim.temperature() >= 1000 ? "machine.impmat.crucible.glow_bright"
                    : sim.temperature() >= 500 ? "machine.impmat.crucible.glow_red"
                    : "machine.impmat.crucible.glow_warm";
            player.sendOverlayMessage(Component.translatable(glowKey));
        } else {
            player.sendOverlayMessage(Component.translatable("machine.impmat.crucible.empty"));
        }
    }

    public int temperature() {
        return sim.temperature();
    }

    private static boolean isAerogelInsulated(ServerLevel level, BlockPos pos) {
        for (net.minecraft.core.Direction d : net.minecraft.core.Direction.Plane.HORIZONTAL) {
            if (level.getBlockState(pos.relative(d)).is(ImperfectMaterials.AEROGEL_BLOCK.get())) return true;
        }
        return false;
    }

    public void measureWithPyrometer(ServerPlayer player) {
        String lid = sim.isSealed() ? "Sealed" : "Open";
        Component lining = sim.lining() == CrucibleSim.Lining.FIREBRICK
                ? Component.literal("Firebrick (").append(ThermalColors.format(1600)).append(")")
                : Component.literal("Clay (").append(ThermalColors.format(1150)).append(")");
        player.sendOverlayMessage(Component.translatable(
                "machine.impmat.pyrometer.reading", ThermalColors.format(sim.temperature()), lining, lid, inputs.size()));
    }

    /** Rapidly cools a hot idle crucible back to ambient when quenched from an adjacent Quench Trough. */
    public boolean quenchCool(ServerLevel server) {
        if (sim.temperature() <= 100) return false;
        sim.restore(sim.lining(), sim.atmosphere(), sim.draft(), sim.isSealed(),
                CrucibleSim.AMBIENT_TEMP, 0, 0, sim.isLiningCracked());
        setChanged();
        syncState(server, worldPosition, getBlockState());
        return true;
    }

    void tick(ServerLevel level, BlockPos pos, BlockState state) {
        int prevTemp = sim.temperature();
        boolean prevCracked = sim.isLiningCracked();
        boolean prevBurning = sim.isBurning();

        CrucibleSim.Outcome thermalEvent = sim.tick();

        if (thermalEvent != null && thermalEvent.failure() == CrucibleSim.Failure.LINING_CRACKED && !prevCracked) {
            level.playSound(null, pos, ImperfectMaterials.LINING_CRACK.get(), SoundSource.BLOCKS, 0.95F, 1.0F);
            level.sendParticles(ParticleTypes.LAVA, pos.getX() + 0.5, pos.getY() + 0.8, pos.getZ() + 0.5,
                    6, 0.2, 0.1, 0.2, 0.03);
            setChanged();
            syncState(level, pos, state);
            return;
        }

        if (sim.isBurning() && !sim.isLiningCracked() && output.isEmpty() && !inputs.isEmpty()) {
            boolean aerogelInsulated = isAerogelInsulated(level, pos);
            // Rain hitting an open hot crucible cools it down unless insulated by Silica Aerogel!
            if (!aerogelInsulated && !sim.isSealed() && level.isRainingAt(pos.above()) && (level.getGameTime() & 7L) == 0L) {
                int cooled = Math.max(CrucibleSim.AMBIENT_TEMP, sim.temperature() - 18);
                sim.restore(sim.lining(), sim.atmosphere(), sim.draft(), sim.isSealed(),
                        cooled, sim.fuelTicks(), sim.liningStress(), sim.isLiningCracked());
                level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5,
                        3, 0.16, 0.1, 0.16, 0.02);
                if ((level.getGameTime() % 40L) == 0L) {
                    level.playSound(null, pos, ImperfectMaterials.QUENCH_SIZZLE.get(), SoundSource.BLOCKS, 0.4F, 1.3F);
                }
            }
            if ((level.getGameTime() & 7L) == 0L) {
                level.sendParticles(ParticleTypes.FLAME, pos.getX() + 0.5, pos.getY() + 0.85, pos.getZ() + 0.5,
                        2, 0.14, 0.05, 0.14, 0.01);
            }
            if ((level.getGameTime() % 40L) == 0L && sim.temperature() >= 600) {
                level.playSound(null, pos, ImperfectMaterials.CRUCIBLE_MELT.get(), SoundSource.BLOCKS, 0.5F, 1.0F);
            }
            tryCompleteProcess(level, pos, state);
        }

        if (prevTemp != sim.temperature() || prevBurning != sim.isBurning() || prevCracked != sim.isLiningCracked()) {
            setChanged();
            syncState(level, pos, state);
        }
    }

    private void tryCompleteProcess(ServerLevel level, BlockPos pos, BlockState state) {
        // 1. Sulfur Vulcanization: 1 Raw Latex + 1 Sulfur in 150..300 C
        if (hasRubberRecipe()) {
            if (sim.temperature() >= CrucibleSim.VULCANIZE_MIN_TEMP && sim.temperature() <= CrucibleSim.VULCANIZE_MAX_TEMP) {
                CrucibleSim.Outcome res = sim.vulcanizeRubber(1, 1);
                if (res.isSuccess()) {
                    inputs.clear();
                    output = new ItemStack(ImperfectMaterials.CURED_RUBBER.get(), 2);
                    sim.restore(sim.lining(), sim.atmosphere(), sim.draft(), sim.isSealed(),
                            sim.temperature(), 0, sim.liningStress(), sim.isLiningCracked());
                    level.playSound(null, pos, ImperfectMaterials.BATCH_READY.get(), SoundSource.BLOCKS, 0.8F, 1.15F);
                    level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5,
                            5, 0.15, 0.1, 0.15, 0.02);
                    setChanged();
                    syncState(level, pos, state);
                }
            }
            return;
        }

        // 2. Tin-Lead Eutectic Solder: 2 Lead + 2 Tin at >= 232 C (low-melt eutectic!)
        int copperCount = 0, tinCount = 0, zincCount = 0, leadCount = 0, galenaCount = 0, boneAshCount = 0;
        float[] copperPurities = new float[MAX_INPUTS];
        for (ItemStack s : inputs) {
            if (isCopperIngot(s)) copperPurities[copperCount++] = purityOf(s);
            else if (s.is(ImperfectMaterials.TIN_INGOT.get())) tinCount++;
            else if (s.is(ImperfectMaterials.ZINC_INGOT.get())) zincCount++;
            else if (s.is(ImperfectMaterials.LEAD_INGOT.get())) leadCount++;
            else if (s.is(ImperfectMaterials.RAW_GALENA.get())) galenaCount++;
            else if (s.is(ImperfectMaterials.BONE_ASH.get())) boneAshCount++;
        }

        if (leadCount == 2 && tinCount == 2 && inputs.size() == 4 && sim.temperature() >= CrucibleSim.Metal.TIN.meltingPoint()) {
            inputs.clear();
            output = new ItemStack(ImperfectMaterials.SOLDER_INGOT.get(), 4);
            sim.restore(sim.lining(), sim.atmosphere(), sim.draft(), sim.isSealed(),
                    sim.temperature(), 0, sim.liningStress(), sim.isLiningCracked());
            level.playSound(null, pos, ImperfectMaterials.BATCH_READY.get(), SoundSource.BLOCKS, 0.85F, 1.2F);
            level.sendParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5,
                    5, 0.15, 0.08, 0.15, 0.02);
            setChanged();
            syncState(level, pos, state);
            return;
        }

        // 3. Bone Ash Cupellation: 2 Raw Galena + 1 Bone Ash at >= 960 C -> 1 Refined Silver Ingot!
        if (galenaCount == 2 && boneAshCount == 1 && inputs.size() == 3 && sim.temperature() >= 960) {
            inputs.clear();
            ItemStack silver = new ItemStack(ImperfectMaterials.SILVER_INGOT.get(), 1);
            GradeStacks.setGrade(silver, MaterialGrade.A);
            output = silver;
            sim.restore(sim.lining(), sim.atmosphere(), sim.draft(), sim.isSealed(),
                    sim.temperature(), 0, sim.liningStress(), sim.isLiningCracked());
            level.playSound(null, pos, ImperfectMaterials.BATCH_READY.get(), SoundSource.BLOCKS, 0.9F, 1.25F);
            level.sendParticles(ParticleTypes.END_ROD, pos.getX() + 0.5, pos.getY() + 0.95, pos.getZ() + 0.5,
                    8, 0.18, 0.15, 0.18, 0.03);
            setChanged();
            syncState(level, pos, state);
            return;
        }

        // 4. Bronze Alloying: 3 Copper + 1 Tin at >= 1085 C

        if (copperCount == 3 && tinCount == 1 && zincCount == 0 && sim.temperature() >= CrucibleSim.Metal.COPPER.meltingPoint()) {
            float[] p = new float[]{copperPurities[0], copperPurities[1], copperPurities[2]};
            CrucibleSim.Outcome res = sim.alloyBronze(3, 1, p);
            if (res.isSuccess()) {
                inputs.clear();
                ItemStack bronze = new ItemStack(ImperfectMaterials.BRONZE_INGOT.get(), res.count());
                GradeStacks.setGrade(bronze, MaterialGrade.fromPurity(res.purity()));
                output = bronze;
                sim.restore(sim.lining(), sim.atmosphere(), sim.draft(), sim.isSealed(),
                        sim.temperature(), 0, sim.liningStress(), sim.isLiningCracked());
                level.playSound(null, pos, ImperfectMaterials.BATCH_READY.get(), SoundSource.BLOCKS, 0.85F, 1.0F);
                level.sendParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5,
                        6, 0.18, 0.08, 0.18, 0.02);
                setChanged();
                syncState(level, pos, state);
            }
            return;
        }

        // 3. Zinc Volatility & Brass Cementation: 3 Copper + 1 Zinc
        if (zincCount > 0 && !sim.isSealed() && CrucibleSim.Metal.ZINC.isBoilingAt(sim.temperature())) {
            // Unsealed Zinc vaporizes at 907 C! Remove zinc, emit dramatic white zinc-oxide plume & hiss!
            inputs.removeIf(s -> s.is(ImperfectMaterials.ZINC_INGOT.get()));
            level.playSound(null, pos, ImperfectMaterials.ZINC_VAPORIZE.get(), SoundSource.BLOCKS, 0.95F, 1.0F);
            level.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, pos.getX() + 0.5, pos.getY() + 0.95, pos.getZ() + 0.5,
                    12, 0.15, 0.25, 0.15, 0.04);
            setChanged();
            syncState(level, pos, state);
            return;
        }

        if (copperCount == 3 && zincCount == 1 && tinCount == 0 && sim.isSealed()
                && sim.temperature() >= CrucibleSim.Metal.COPPER.meltingPoint()) {
            float[] p = new float[]{copperPurities[0], copperPurities[1], copperPurities[2]};
            CrucibleSim.Outcome res = sim.alloyBrass(3, 1, p);
            if (res.isSuccess()) {
                inputs.clear();
                ItemStack brass = new ItemStack(ImperfectMaterials.BRASS_INGOT.get(), res.count());
                GradeStacks.setGrade(brass, MaterialGrade.fromPurity(res.purity()));
                output = brass;
                sim.restore(sim.lining(), sim.atmosphere(), sim.draft(), sim.isSealed(),
                        sim.temperature(), 0, sim.liningStress(), sim.isLiningCracked());
                level.playSound(null, pos, ImperfectMaterials.BATCH_READY.get(), SoundSource.BLOCKS, 0.85F, 1.1F);
                level.sendParticles(ParticleTypes.POOF, pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5,
                        6, 0.18, 0.08, 0.18, 0.02);
                setChanged();
                syncState(level, pos, state);
            }
        }
    }

    private boolean hasRubberRecipe() {
        return inputs.size() == 2
                && inputs.stream().anyMatch(s -> s.is(ImperfectMaterials.RAW_LATEX.get()))
                && inputs.stream().anyMatch(s -> s.is(ImperfectMaterials.SULFUR.get()));
    }

    private static boolean isCopperIngot(ItemStack s) {
        return s.is(ImperfectMaterials.COPPER_INGOT.get()) || s.is(Items.COPPER_INGOT);
    }

    private static boolean isReactant(ItemStack s) {
        return isCopperIngot(s)
                || s.is(ImperfectMaterials.TIN_INGOT.get())
                || s.is(ImperfectMaterials.ZINC_INGOT.get())
                || s.is(ImperfectMaterials.LEAD_INGOT.get())
                || s.is(ImperfectMaterials.RAW_GALENA.get())
                || s.is(ImperfectMaterials.BONE_ASH.get())
                || s.is(ImperfectMaterials.RAW_LATEX.get())
                || s.is(ImperfectMaterials.SULFUR.get());
    }

    private static float purityOf(ItemStack s) {
        return switch (GradeStacks.getGrade(s)) {
            case D -> 0.55F;
            case C -> 0.78F;
            case B -> 0.90F;
            case A -> 0.97F;
            case S -> 0.9995F;
        };
    }

    private int visualStage() {
        if (sim.isLiningCracked()) return 3;
        if (!output.isEmpty()) return 2;
        if (sim.isBurning() || sim.temperature() >= 500) return 1;
        return 0;
    }

    private void syncState(ServerLevel level, BlockPos pos, BlockState state) {
        BlockState next = state
                .setValue(AlloyCrucibleBlock.STAGE, visualStage())
                .setValue(AlloyCrucibleBlock.SEALED, sim.isSealed())
                .setValue(AlloyCrucibleBlock.FIREBRICK, sim.lining() == CrucibleSim.Lining.FIREBRICK);
        if (next != state) {
            level.setBlock(pos, next, Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null) {
            for (ItemStack s : inputs) {
                if (!s.isEmpty()) Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), s);
            }
            if (!output.isEmpty()) {
                Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), output);
            }
        }
        inputs.clear();
        output = ItemStack.EMPTY;
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putInt("lining", sim.lining().ordinal());
        out.putInt("atmosphere", sim.atmosphere().ordinal());
        out.putInt("draft", sim.draft().ordinal());
        out.putBoolean("sealed", sim.isSealed());
        out.putInt("temp", sim.temperature());
        out.putInt("fuel", sim.fuelTicks());
        out.putInt("stress", sim.liningStress());
        out.putBoolean("cracked", sim.isLiningCracked());
        out.putInt("input_count", inputs.size());
        for (int i = 0; i < inputs.size(); i++) {
            out.store("in_" + i, ItemStack.CODEC, inputs.get(i));
        }
        if (!output.isEmpty()) {
            out.store("output", ItemStack.CODEC, output);
        }
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        CrucibleSim.Lining[] linings = CrucibleSim.Lining.values();
        CrucibleSim.Atmosphere[] atmos = CrucibleSim.Atmosphere.values();
        CrucibleSim.Draft[] drafts = CrucibleSim.Draft.values();
        sim.restore(
                linings[Math.clamp(in.getIntOr("lining", 0), 0, linings.length - 1)],
                atmos[Math.clamp(in.getIntOr("atmosphere", 1), 0, atmos.length - 1)],
                drafts[Math.clamp(in.getIntOr("draft", 1), 0, drafts.length - 1)],
                in.getBooleanOr("sealed", false),
                in.getIntOr("temp", CrucibleSim.AMBIENT_TEMP),
                in.getIntOr("fuel", 0),
                in.getIntOr("stress", 0),
                in.getBooleanOr("cracked", false)
        );
        inputs.clear();
        int count = Math.clamp(in.getIntOr("input_count", 0), 0, MAX_INPUTS);
        for (int i = 0; i < count; i++) {
            in.read("in_" + i, ItemStack.CODEC).ifPresent(inputs::add);
        }
        output = in.read("output", ItemStack.CODEC).orElse(ItemStack.EMPTY);
    }
}
