package me.swpie.impat.lab.fuzz;

import me.swpie.impat.lab.fuzz.Kind.Cell;
import me.swpie.impat.lab.fuzz.Kind.Items;
import me.swpie.impat.lab.fuzz.Program.Block;
import me.swpie.impat.lab.fuzz.Program.Step;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A small abstract interpreter of a {@link Program}. It decides whether the program is a valid scenario
 * (every break hits a block, every reload has room, no outcome depends on a tick-order detail) and predicts
 * the parts the scenario must declare: which items are consumed or produced, where reload copies go and
 * which wait conditions hold. It mirrors the mod's rules for the blocks in {@link Kind}; when it cannot be
 * sure of an outcome it rejects the program instead of guessing.
 *
 * <p>Runs are kept short (see {@link Generator#MAX_TICK}) so that no furnace batch can finish: the shortest
 * batch takes 200 ticks. The only in-run recipe is the trip hammer's fourth strike.
 */
final class Model {
    static final int STRIKES = 4;
    /** A strike sets a 6-tick cooldown. Between 5 and 7 ticks the outcome depends on tick order. */
    static final int SURE_READY = 8;
    static final int SURE_COOLING = 4;

    private Model() {
    }

    record Condition(String block, Map<String, String> properties) {}

    record Evaluation(boolean valid, String reason, Map<String, Integer> consumed, Map<String, Integer> produced,
                      List<List<Cell>> copyOffsets, List<Condition> waits) {
        static Evaluation invalid(String reason) {
            return new Evaluation(false, reason, Map.of(), Map.of(), List.of(), List.of());
        }
    }

    static Evaluation evaluate(Program program) {
        try {
            return new State(program).run();
        } catch (Invalid invalid) {
            return Evaluation.invalid(invalid.getMessage());
        }
    }

    private static final class Invalid extends RuntimeException {
        Invalid(String message) {
            super(message, null, false, false);
        }
    }

    private record Stack(String item, int count) {}

    private static final class Machine {
        final Block block;
        boolean present = true;
        // Furnaces
        String charge;
        boolean firing;
        // Hammers
        String workpiece;
        int strikes;
        int lastStrike = Integer.MIN_VALUE / 2;
        // Dupe box
        String stored;
        int storedCount;

        Machine(Block block) {
            this.block = block;
        }
    }

    private static final class State {
        final Program program;
        final Stack[] inventory = new Stack[36];
        final Map<String, Machine> machines = new LinkedHashMap<>();
        /** Cells that hold a declared block, a block's second half, or a reload copy. */
        final Set<Cell> used = new HashSet<>();
        final Set<Cell> campfires = new HashSet<>();
        final Set<Cell> anvils = new HashSet<>();
        /** Blocks that some reload copied, as its target or as part of the copy. */
        final Set<String> copied = new HashSet<>();
        int mirroredTick = -1;
        final Map<String, Integer> consumed = new HashMap<>();
        final Map<String, Integer> produced = new HashMap<>();
        final List<List<Cell>> copyOffsets = new ArrayList<>();
        final List<Condition> waits = new ArrayList<>();

        State(Program program) {
            this.program = program;
        }

        Evaluation run() {
            Set<String> names = new HashSet<>();
            for (Block block : program.blocks()) {
                require(block.name().matches("[a-z0-9_]+") && names.add(block.name()), "duplicate block name");
                for (Cell offset : block.kind().footprint()) {
                    Cell cell = block.pos().plus(offset);
                    require(cell.inBounds(), "block outside the arena");
                    require(used.add(cell), "overlapping blocks");
                }
                require(headroom(block.kind(), block.pos()), "bloomery smoke above the arena");
                if (block.kind() == Kind.CAMPFIRE) campfires.add(block.pos());
                if (block.kind() == Kind.HAMMER) anvils.add(block.pos().plus(Cell.ANVIL));
                machines.put(block.name(), new Machine(block));
            }
            for (Block block : program.blocks()) {
                if (block.kind() == Kind.HAMMER) require(!names.contains(Program.anvil(block.name())), "name clash");
            }
            Set<Integer> slots = new HashSet<>();
            for (Program.Supply supply : program.inventory()) {
                require(supply.slot() >= 0 && supply.slot() < 9 && slots.add(supply.slot()), "bad inventory slot");
                require(supply.count() >= 1 && supply.count() <= Items.maxStack(supply.item()), "bad stack size");
                inventory[supply.slot()] = new Stack(supply.item(), supply.count());
            }
            int previous = 1;
            for (Step step : program.steps()) {
                require(step.at() >= previous && step.at() <= Generator.MAX_TICK, "actions out of order");
                previous = step.at();
                Block owner = program.owner(step.target());
                require(owner != null, "unknown target");
                copyOffsets.add(List.of());
                waits.add(null);
                Machine machine = machines.get(owner.name());
                boolean anvil = !owner.name().equals(step.target());
                if (!step.type().equals("wait") && !step.type().equals("save_reload") && copied.contains(owner.name())) {
                    // The recorder snapshots block states between actions, so two mirrored actions in one tick
                    // interleave the original's and the copy's events differently.
                    require(mirroredTick != step.at(), "two mirrored actions in one tick");
                    mirroredTick = step.at();
                }
                switch (step.type()) {
                    case "use", "sneak_use" -> {
                        require(step.slot() >= 0 && step.slot() < 9, "bad slot");
                        // Opening a container menu closes later by distance, at a tick that differs per player.
                        require(owner.kind() != Kind.CHEST && owner.kind() != Kind.BARREL, "container menus");
                        if (machine.present) use(machine, anvil, step);
                    }
                    case "break" -> breakBlock(machine, step);
                    case "save_reload" -> saveReload(machine, anvil, step);
                    case "wait" -> waits.set(waits.size() - 1, condition(machine, anvil));
                    default -> throw new Invalid("unknown action " + step.type());
                }
            }
            return new Evaluation(true, null, Map.copyOf(consumed), Map.copyOf(produced), List.copyOf(copyOffsets),
                    java.util.Collections.unmodifiableList(new ArrayList<>(waits)));
        }

        private Condition condition(Machine machine, boolean anvil) {
            if (!machine.present) return new Condition("minecraft:air", Map.of());
            if (machine.firing) return new Condition(null, Map.of("lit", "true"));
            return new Condition(machine.block.kind().block, anvil ? Map.of("extension", "true") : Map.of());
        }

        private void use(Machine machine, boolean anvil, Step step) {
            boolean sneaking = step.type().equals("sneak_use");
            Stack held = inventory[step.slot()];
            String item = held == null ? null : held.item();
            switch (machine.block.kind()) {
                case ROASTER, BLOOMERY -> {
                    boolean roaster = machine.block.kind() == Kind.ROASTER;
                    boolean fuel = Items.CHARCOAL.equals(item) || roaster && Items.COAL.equals(item);
                    boolean feed = item != null && Items.FEEDS.contains(item) && (!roaster || item.equals(Items.CHALCOPYRITE));
                    if (fuel || feed) {
                        if (machine.firing) return;
                        if (fuel) {
                            if (machine.charge == null) return;
                            machine.firing = true;
                            take(step.slot());
                            consumed.merge(item, 1, Integer::sum);
                        } else if (machine.charge == null) {
                            machine.charge = item;
                            take(step.slot());
                        }
                    } else if (sneaking && !machine.firing && machine.charge != null) {
                        give(machine.charge, step.slot());
                        machine.charge = null;
                    }
                    // Otherwise: a status message, or the bellows of a firing bloomery. Neither moves items.
                }
                case HAMMER -> {
                    boolean bloom = Items.BLOOM.equals(item);
                    if (anvil) {
                        if (bloom) {
                            if (machine.workpiece != null) return;
                            machine.workpiece = Items.BLOOM;
                            take(step.slot());
                            machine.strikes = 0;
                            machine.lastStrike = Integer.MIN_VALUE / 2;
                        } else if (machine.workpiece != null && (machine.workpiece.equals(Items.INGOT) || sneaking)) {
                            give(machine.workpiece, step.slot());
                            machine.workpiece = null;
                            machine.lastStrike = Integer.MIN_VALUE / 2;
                        }
                    } else if (!bloom) {
                        crank(machine, step.at());
                    }
                }
                case DUPE_BOX -> {
                    if (sneaking) {
                        if (machine.stored != null) {
                            for (int i = 0; i < machine.storedCount; i++) give(machine.stored, step.slot());
                            machine.stored = null;
                            machine.storedCount = 0;
                        }
                    } else if (item != null && (machine.stored == null || machine.stored.equals(item))
                            && machine.storedCount < Items.maxStack(item)) {
                        machine.stored = item;
                        machine.storedCount++;
                        take(step.slot());
                    }
                }
                default -> {
                    // Assay block, chest, barrel and campfire: no item moves with this vocabulary.
                }
            }
        }

        private void crank(Machine machine, int now) {
            if (machine.workpiece == null || machine.workpiece.equals(Items.INGOT)) return;
            Cell anvil = machine.block.pos().plus(Cell.ANVIL);
            boolean heat = campfires.stream().anyMatch(anvil::adjacent);
            // Without a campfire the anvil never heats up, so a crank only reports that it needs heat.
            if (!heat) return;
            int gap = now - machine.lastStrike;
            if (gap <= SURE_COOLING) return;
            require(gap >= SURE_READY, "crank timing depends on tick order");
            machine.lastStrike = now;
            if (++machine.strikes == STRIKES) {
                machine.workpiece = Items.INGOT;
                consumed.merge(Items.BLOOM, 1, Integer::sum);
                produced.merge(Items.INGOT, 1, Integer::sum);
            }
        }

        private void breakBlock(Machine machine, Step step) {
            require(machine.present, "break of a missing block");
            require(machine.block.kind() != Kind.CAMPFIRE, "campfires stay");
            require(step.slot() >= 0 && step.slot() < 9, "bad slot");
            Stack held = inventory[step.slot()];
            String drop = machine.block.kind().drop(held == null ? null : held.item());
            if (drop != null) produced.merge(drop, 1, Integer::sum);
            // Contents (charge, workpiece, stored items) fall out as drops and stay counted.
            machine.present = false;
            machine.firing = false;
        }

        private void saveReload(Machine machine, boolean anvil, Step step) {
            require(machine.present && machine.block.kind().blockEntity && !anvil, "nothing to reload");
            // A save is recorded as an action on the saved block. A copy made earlier that includes this block
            // (its own reload, or a hammer's campfire) never sees that action, so its timeline would differ.
            require(!copied.contains(machine.block.name()), "block already copied");
            require(step.into() != null, "reload without destination");
            Block block = machine.block;
            List<Cell> offsets = new ArrayList<>(block.kind().footprint().subList(1, block.kind().footprint().size()));
            List<Cell> copiedCampfires = new ArrayList<>();
            if (block.kind() == Kind.HAMMER) {
                Cell bed = block.pos().plus(Cell.ANVIL);
                for (Block other : program.blocks()) {
                    if (other.kind() == Kind.CAMPFIRE && other.pos().adjacent(bed)) {
                        offsets.add(other.pos().minus(block.pos()));
                    }
                }
            }
            List<Cell> cells = new ArrayList<>();
            cells.add(step.into());
            for (Cell offset : offsets) cells.add(step.into().plus(offset));
            for (Cell cell : cells) require(cell.inBounds() && !used.contains(cell), "no room for the reload copy");
            require(headroom(block.kind(), step.into()), "bloomery smoke above the arena");
            for (int i = 1; i < cells.size(); i++) {
                if (!offsets.get(i - 1).equals(Cell.ANVIL) && !offsets.get(i - 1).equals(new Cell(0, 1, 0))) {
                    copiedCampfires.add(cells.get(i));
                }
            }
            // A copy must sit in the same surroundings: heat reaches an anvil from any adjacent campfire.
            Cell copyAnvil = block.kind() == Kind.HAMMER ? step.into().plus(Cell.ANVIL) : null;
            for (Cell fire : campfires) require(copyAnvil == null || !fire.adjacent(copyAnvil), "copy anvil near a campfire");
            for (Cell fire : copiedCampfires) {
                for (Cell other : anvils) require(!fire.adjacent(other), "copied campfire near an anvil");
            }
            copied.add(block.name());
            for (Block other : program.blocks()) {
                if (offsets.contains(other.pos().minus(block.pos()))) copied.add(other.name());
            }
            used.addAll(cells);
            campfires.addAll(copiedCampfires);
            if (copyAnvil != null) anvils.add(copyAnvil);
            copyOffsets.set(copyOffsets.size() - 1, List.copyOf(offsets));
        }

        /**
         * A bloomery's bellows smoke rises from the top of its shaft (2 blocks up). The recorder only sees effects
         * inside the arena, so a bloomery too high would hide the smoke of the original but not of its copy.
         */
        private static boolean headroom(Kind kind, Cell pos) {
            return kind != Kind.BLOOMERY || pos.y() + 2 < Cell.SIZE_Y;
        }

        private void take(int slot) {
            Stack stack = inventory[slot];
            inventory[slot] = stack.count() == 1 ? null : new Stack(stack.item(), stack.count() - 1);
        }

        /** Mirrors Inventory.placeItemBackInInventory: the selected slot, then any matching stack, then the first free slot. */
        private void give(String item, int selected) {
            // Ingots carry a grade the model does not track, so two ingots might not stack.
            if (item.equals(Items.INGOT)) {
                for (Stack stack : inventory) require(stack == null || !stack.item().equals(Items.INGOT), "ingot grades");
            }
            int slot = -1;
            if (fits(inventory[selected], item)) {
                slot = selected;
            } else {
                for (int i = 0; i < inventory.length && slot < 0; i++) if (fits(inventory[i], item)) slot = i;
                for (int i = 0; i < inventory.length && slot < 0; i++) if (inventory[i] == null) slot = i;
            }
            require(slot >= 0, "inventory full");
            Stack stack = inventory[slot];
            inventory[slot] = new Stack(item, stack == null ? 1 : stack.count() + 1);
        }

        private static boolean fits(Stack stack, String item) {
            return stack != null && stack.item().equals(item) && stack.count() < Items.maxStack(item);
        }

        private static void require(boolean condition, String reason) {
            if (!condition) throw new Invalid(reason);
        }
    }
}
