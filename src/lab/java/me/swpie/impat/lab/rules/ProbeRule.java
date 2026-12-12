package me.swpie.impat.lab.rules;

import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.foundation.ModDataComponents;
import me.swpie.impat.lab.Scenario;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.Container;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HopperBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.piston.PistonBaseBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

/**
 * Acts on one scenario block mid-process the way vanilla can, then checks that no item was lost or
 * duplicated. Items of the fixture's own blocks (the machine, hoppers, pistons) are left out of the balance,
 * since breaking or blowing up a block legitimately turns it into an item, or into nothing.
 */
public final class ProbeRule implements LabRule {
    public static final String HOPPER_IN = "hopper_in";
    public static final String HOPPER_OUT = "hopper_out";
    public static final String PISTON = "piston";
    public static final String EXPLOSION = "explosion";
    public static final String BREAK = "break";
    public static final String CHUNK_RELOAD = "chunk_reload";
    public static final List<String> KINDS = List.of(HOPPER_IN, HOPPER_OUT, PISTON, EXPLOSION, BREAK, CHUNK_RELOAD);
    public static final String CONSERVATION = "probe_item_conservation";
    public static final String NO_DUPLICATION = "probe_no_duplication";
    /** Ticks a probe run continues after acting, enough for a hopper to move five items. */
    public static final int SETTLE = 40;
    private static final float EXPLOSION_POWER = 3.0F;

    private final Scenario.Probe probe;
    private final Set<Identifier> fixtureItems = new HashSet<>();
    private final List<String> notes = new ArrayList<>();
    private Map<Identifier, Long> before;
    private String failure;
    private BlockState pushed;
    private BlockPos pushedTo;
    private boolean expectMove;

    public ProbeRule(Scenario.Probe probe) {
        this.probe = probe;
    }

    @Override
    public String name() {
        return CONSERVATION;
    }

    /** Whether a run of this probe keeps the whole scenario and its expectations. */
    public static boolean keepsScenario(String kind) {
        return kind.equals(CHUNK_RELOAD);
    }

    /** Act on the target. Called once, at the start of the probe tick, before that tick's actions. */
    public void apply(RunContext run) {
        BlockPos target = run.scenario().blocks().get(probe.target()).pos();
        BlockPos at = run.absolute(target);
        if (run.level().getBlockEntity(at) == null) {
            failure = "no block entity at " + probe.target() + " when the probe acted at tick " + run.now();
            return;
        }
        noteFixture(run);
        switch (probe.kind()) {
            case HOPPER_IN -> hopperIn(run, target);
            case HOPPER_OUT -> hopperOut(run, target);
            case PISTON -> piston(run, target);
            case EXPLOSION -> explosion(run, target);
            case BREAK -> breakTarget(run, at);
            case CHUNK_RELOAD -> chunkReload(run);
            default -> throw new IllegalStateException("Unknown probe " + probe.kind());
        }
        if (before == null) before = counted(run);
    }

    private void hopperIn(RunContext run, BlockPos target) {
        BlockPos hopper = null;
        Direction facing = null;
        for (Direction side : List.of(Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST)) {
            if (free(run, target.relative(side))) {
                hopper = target.relative(side);
                facing = side.getOpposite();
                break;
            }
        }
        if (hopper == null) {
            failure = "no free position above or beside " + probe.target() + " for a hopper";
            return;
        }
        place(run, hopper, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, facing));
        if (run.level().getBlockEntity(run.absolute(hopper)) instanceof Container container) seed(run, container);
        notes.add("hopper at [" + hopper.toShortString() + "] facing " + facing.getName() + ", loaded with the scenario's starting items");
    }

    private void hopperOut(RunContext run, BlockPos target) {
        BlockPos hopper = target.below();
        if (!free(run, hopper)) {
            failure = "no free position below " + probe.target() + " for a hopper";
            return;
        }
        if (run.level().getBlockEntity(run.absolute(target)) instanceof Container container && container.isEmpty()) {
            seed(run, container);
            notes.add("seeded the empty container with the scenario's starting items");
        }
        // Point the hopper at air: it collects without passing items on.
        Direction facing = Direction.DOWN;
        for (Direction side : Direction.Plane.HORIZONTAL) {
            if (free(run, hopper.relative(side))) {
                facing = side;
                break;
            }
        }
        place(run, hopper, Blocks.HOPPER.defaultBlockState().setValue(HopperBlock.FACING, facing));
        notes.add("hopper at [" + hopper.toShortString() + "] pulling from above");
    }

    private void piston(RunContext run, BlockPos target) {
        for (Direction side : Direction.Plane.HORIZONTAL) {
            BlockPos piston = target.relative(side);
            if (!free(run, piston)) continue;
            BlockPos power = null;
            for (BlockPos candidate : List.of(piston.relative(side), piston.above(), piston.below())) {
                if (free(run, candidate)) {
                    power = candidate;
                    break;
                }
            }
            if (power == null) continue;
            Direction push = side.getOpposite();
            BlockState state = run.level().getBlockState(run.absolute(target));
            expectMove = free(run, target.relative(push))
                    && PistonBaseBlock.isPushable(state, run.level(), run.absolute(target), push, true, push);
            pushed = state;
            pushedTo = target.relative(push);
            place(run, piston, Blocks.PISTON.defaultBlockState().setValue(PistonBaseBlock.FACING, push));
            place(run, power, Blocks.REDSTONE_BLOCK.defaultBlockState());
            notes.add("piston at [" + piston.toShortString() + "] pushing " + push.getName() + "; the block is "
                    + (expectMove ? "movable or breaks when pushed" : "immovable or blocked"));
            return;
        }
        failure = "no free positions beside " + probe.target() + " for a piston and its power";
    }

    private void explosion(RunContext run, BlockPos target) {
        BlockPos centre = null;
        for (Direction side : List.of(Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, Direction.UP)) {
            if (free(run, target.relative(side))) {
                centre = target.relative(side);
                break;
            }
        }
        if (centre == null) {
            failure = "no free position next to " + probe.target() + " for an explosion";
            return;
        }
        // Vanilla explosions destroy loose item entities, so items already on the ground are set aside.
        int aside = 0;
        for (ItemEntity item : looseItems(run)) {
            aside += item.getItem().getCount();
            item.discard();
        }
        if (aside > 0) notes.add(aside + " loose items set aside first");
        before = counted(run);
        Vec3 point = Vec3.atCenterOf(run.absolute(centre));
        run.level().explode(null, point.x, point.y, point.z, EXPLOSION_POWER, Level.ExplosionInteraction.BLOCK);
        notes.add("explosion of power " + EXPLOSION_POWER + " at [" + centre.toShortString() + "]; the block "
                + (run.level().getBlockState(run.absolute(target)).is(Blocks.AIR) ? "was destroyed" : "survived"));
    }

    private void breakTarget(RunContext run, BlockPos at) {
        var player = run.player();
        BlockState state = run.level().getBlockState(at);
        before = counted(run);
        player.getInventory().setSelectedSlot(8);
        if (!player.gameMode.destroyBlock(at) || run.level().getBlockState(at).is(state.getBlock())) {
            failure = "the player could not break " + probe.target();
            return;
        }
        notes.add("broken by the player at tick " + run.now());
    }

    private void chunkReload(RunContext run) {
        var level = run.level();
        var registries = level.registryAccess();
        int reloaded = 0;
        var positions = new ArrayList<BlockPos>();
        run.helper().forEveryBlockInStructure(relative -> positions.add(run.absolute(relative)));
        for (BlockPos pos : positions) {
            BlockEntity old = level.getBlockEntity(pos);
            if (old == null) continue;
            BlockState state = level.getBlockState(pos);
            CompoundTag saved = old.saveWithFullMetadata(registries);
            // As LevelChunk unloading its block entities, then loading them from the saved chunk.
            old.onChunkUnloaded();
            var chunk = level.getChunkAt(pos);
            chunk.removeBlockEntity(pos);
            BlockEntity fresh = BlockEntity.loadStatic(pos, state, saved.copy(), registries);
            if (fresh == null) {
                failure = "could not load the block entity at " + pos.toShortString() + " from its saved chunk data";
                return;
            }
            chunk.addAndRegisterBlockEntity(fresh);
            if (!saved.equals(fresh.saveWithFullMetadata(registries))) {
                failure = "saved data changed across the reload at [" + pos.subtract(run.absolute(BlockPos.ZERO)).toShortString() + "]";
            }
            reloaded++;
        }
        notes.add("unloaded and reloaded " + reloaded + " block " + (reloaded == 1 ? "entity" : "entities") + " at tick " + run.now());
    }

    private static List<ItemEntity> looseItems(RunContext run) {
        return run.level().getEntitiesOfClass(ItemEntity.class, area(run));
    }

    /** Explosions throw items, so probe runs count loose items in a wider box around the test area. */
    public static AABB area(RunContext run) {
        return run.helper().getBounds().inflate(8);
    }

    private void seed(RunContext run, Container container) {
        List<ItemStack> seeds = new ArrayList<>();
        for (Scenario.Supply supply : run.scenario().inventory()) {
            ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.getValue(supply.item()), supply.count());
            if (supply.purity() != null) stack.set(ModDataComponents.PURITY.get(), supply.purity());
            seeds.add(stack);
        }
        if (seeds.isEmpty()) seeds.add(new ItemStack(net.minecraft.world.item.Items.COBBLESTONE, 4));
        for (int slot = 0; slot < Math.min(seeds.size(), container.getContainerSize()); slot++) {
            container.setItem(slot, seeds.get(slot));
        }
        container.setChanged();
    }

    private void place(RunContext run, BlockPos relative, BlockState state) {
        fixtureItems.add(BuiltInRegistries.ITEM.getKey(state.getBlock().asItem()));
        run.level().setBlock(run.absolute(relative), state, Block.UPDATE_ALL);
    }

    private static boolean free(RunContext run, BlockPos relative) {
        return run.helper().getBounds().contains(Vec3.atCenterOf(run.absolute(relative)))
                && run.level().getBlockState(run.absolute(relative)).isAir();
    }

    private void noteFixture(RunContext run) {
        run.helper().forEveryBlockInStructure(relative -> {
            Block block = run.level().getBlockState(run.absolute(relative)).getBlock();
            Item item = block.asItem();
            if (item != net.minecraft.world.item.Items.AIR) fixtureItems.add(BuiltInRegistries.ITEM.getKey(item));
            // Vanilla campfires drop charcoal or soul soil when broken or exploded without Silk Touch.
            if (block == Blocks.CAMPFIRE) fixtureItems.add(BuiltInRegistries.ITEM.getKey(net.minecraft.world.item.Items.CHARCOAL));
            if (block == Blocks.SOUL_CAMPFIRE) fixtureItems.add(BuiltInRegistries.ITEM.getKey(net.minecraft.world.item.Items.SOUL_SOIL));
            if (block == ImperfectMaterials.TAPPED_RUBBER_LOG.get()) {
                fixtureItems.add(BuiltInRegistries.ITEM.getKey(ImperfectMaterials.RUBBER_LOG_ITEM.get()));
                fixtureItems.add(BuiltInRegistries.ITEM.getKey(ImperfectMaterials.LATEX_TAP.get()));
            }
        });
    }

    private Map<Identifier, Long> counted(RunContext run) {
        Map<Identifier, Long> counts = new TreeMap<>(Items.counts(run.primaryItems()));
        counts.keySet().removeAll(fixtureItems);
        return counts;
    }

    @Override
    public RuleResult evaluate(RunContext run) {
        return evaluateAll(run).getFirst();
    }

    @Override
    public List<RuleResult> evaluateAll(RunContext run) {
        String where = probe.kind() + " on " + probe.target() + " at tick " + probe.at();
        if (keepsScenario(probe.kind())) {
            if (failure == null && notes.isEmpty()) failure = "the run ended before the probe acted at tick " + probe.at();
            return List.of(new RuleResult("probe_" + probe.kind(), failure == null,
                    where + ": " + (failure != null ? failure : String.join("; ", notes)
                            + "; saved data reloads unchanged and the scenario's own rules below still apply")));
        }
        if (failure == null && before == null) failure = "the run ended before the probe acted at tick " + probe.at();
        if (failure != null) {
            return List.of(new RuleResult(CONSERVATION, false, where + ": " + failure),
                    new RuleResult(NO_DUPLICATION, false, where + ": " + failure));
        }
        noteFixture(run);
        Map<Identifier, Long> after = counted(run);
        Map<Identifier, Long> start = new TreeMap<>(before);
        start.keySet().removeAll(fixtureItems);
        String moved = pistonOutcome(run);
        var detail = new StringBuilder(where).append(": ").append(String.join("; ", notes));
        if (moved != null) detail.append("; ").append(moved);
        detail.append("; before: ").append(Items.describe(start)).append("; after: ").append(Items.describe(after));
        if (!fixtureItems.isEmpty()) detail.append(" (not counted: fixture items ").append(String.join(", ",
                fixtureItems.stream().map(Identifier::toString).sorted().toList())).append(")");
        boolean conserved = matchesWithTransforms(run, start, after) && (moved == null || !moved.startsWith("FAIL"));
        var gained = new TreeMap<Identifier, Long>();
        after.forEach((item, count) -> {
            long extra = count - start.getOrDefault(item, 0L) - produced(run, item);
            if (extra > 0) gained.put(item, extra);
        });
        String duplication = gained.isEmpty() ? "no item count rose beyond what the declared transforms produce"
                : "gained " + Items.describe(gained);
        return List.of(new RuleResult(CONSERVATION, conserved, detail.toString()),
                new RuleResult(NO_DUPLICATION, gained.isEmpty(), where + ": " + duplication));
    }

    private String pistonOutcome(RunContext run) {
        if (pushed == null) return null;
        BlockPos target = run.scenario().blocks().get(probe.target()).pos();
        boolean stayed = run.level().getBlockState(run.absolute(target)).is(pushed.getBlock());
        boolean moved = run.level().getBlockState(run.absolute(pushedTo)).is(pushed.getBlock());
        if (!expectMove && !stayed) return "FAIL: the block left its position although it is immovable";
        return stayed ? "the piston did not move it" : moved ? "the piston moved it" : "the piston destroyed it";
    }

    private static long produced(RunContext run, Identifier item) {
        long total = 0;
        for (Scenario.Transform transform : run.scenario().transforms()) total += transform.produce().getOrDefault(item, 0);
        return total;
    }

    /** Equal, or equal after some subset of the declared transforms completed during the probe. */
    private static boolean matchesWithTransforms(RunContext run, Map<Identifier, Long> before, Map<Identifier, Long> after) {
        List<Scenario.Transform> transforms = run.scenario().transforms();
        int subsets = 1 << Math.min(transforms.size(), 6);
        for (int mask = 0; mask < subsets; mask++) {
            Map<Identifier, Long> expected = new TreeMap<>(before);
            for (int index = 0; index < Math.min(transforms.size(), 6); index++) {
                if ((mask & 1 << index) == 0) continue;
                transforms.get(index).consume().forEach((item, count) -> Items.add(expected, item, -count));
                transforms.get(index).produce().forEach((item, count) -> Items.add(expected, item, count));
            }
            if (expected.equals(after)) return true;
        }
        return false;
    }
}
