package me.swpie.impat.lab.fuzz;

import me.swpie.impat.lab.fuzz.Kind.Cell;
import me.swpie.impat.lab.fuzz.Kind.Items;
import me.swpie.impat.lab.fuzz.Program.Block;
import me.swpie.impat.lab.fuzz.Program.Step;
import me.swpie.impat.lab.fuzz.Program.Supply;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.SplittableRandom;

/**
 * Draws random programs from a seed. The same (seed, index, vocabulary) always gives the same program, and every
 * program it returns is accepted by {@link Model}: each step is drawn, checked against the model, and redrawn if invalid.
 */
final class Generator {
    /** Last tick an action may use. Below the shortest furnace batch (200 ticks), so batches never finish in a run. */
    static final int MAX_TICK = 140;

    enum Vocabulary {
        /** The mod's machines and a few vanilla blocks. */
        MOD(List.of(Kind.ASSAY, Kind.ROASTER, Kind.BLOOMERY, Kind.HAMMER, Kind.WATERWHEEL, Kind.WATER_PUMP, Kind.CHEST, Kind.BARREL, Kind.CAMPFIRE),
                List.of(5, 10, 10, 10, 6, 8, 4, 4, 3),
                List.of(Items.PICKAXE, Items.CHARCOAL, Items.COAL, Items.MALACHITE, Items.CHALCOPYRITE,
                        Items.NATIVE_COPPER, Items.DUST, Items.BLOOM, Items.GASKET)),
        /** The planted bug and two harmless neighbours, for the harness self-test. */
        PLANTED(List.of(Kind.DUPE_BOX, Kind.CHEST, Kind.ASSAY), List.of(3, 1, 1),
                List.of(Items.PICKAXE, Items.CHARCOAL, Items.MALACHITE, Items.BLOOM));

        final List<Kind> kinds;
        final List<Integer> weights;
        final List<String> items;

        Vocabulary(List<Kind> kinds, List<Integer> weights, List<String> items) {
            this.kinds = kinds;
            this.weights = weights;
            this.items = items;
        }
    }

    private final SplittableRandom random;
    private final Vocabulary vocabulary;
    private final List<Integer> weights;

    private Generator(long seed, int index, Vocabulary vocabulary, Set<Kind> excluded) {
        // Each index gets its own stream, so run i does not depend on how many runs came before it.
        this.random = new SplittableRandom(mix(seed) ^ mix(index * 0x9E3779B97F4A7C15L + 1));
        this.vocabulary = vocabulary;
        // Excluded kinds keep their place in the list (weight 0) so the other draws stay the same.
        var weights = new ArrayList<Integer>();
        for (int i = 0; i < vocabulary.kinds.size(); i++) {
            weights.add(excluded.contains(vocabulary.kinds.get(i)) ? 0 : vocabulary.weights.get(i));
        }
        if (weights.stream().allMatch(weight -> weight == 0)) throw new IllegalArgumentException("Every block kind is excluded");
        this.weights = weights;
    }

    /** {@code excluded} block kinds are never placed, for fuzzing around a known bug. */
    static Program generate(long seed, int index, Vocabulary vocabulary, Set<Kind> excluded) {
        var generator = new Generator(seed, index, vocabulary, excluded);
        for (int attempt = 0; attempt < 100; attempt++) {
            Program program = generator.attempt();
            if (program != null) return program;
        }
        throw new IllegalStateException("Could not generate a valid program for seed " + seed + ", index " + index);
    }

    private static long mix(long z) {
        z = (z ^ (z >>> 30)) * 0xBF58476D1CE4E5B9L;
        z = (z ^ (z >>> 27)) * 0x94D049BB133111EBL;
        return z ^ (z >>> 31);
    }

    private Program attempt() {
        var blocks = new ArrayList<Block>();
        var used = new HashSet<Cell>();
        int count = 1 + random.nextInt(4);
        for (int i = 0; i < count; i++) {
            Kind kind = pick(vocabulary.kinds, weights);
            Cell pos = freeCell(kind, used);
            if (pos == null) continue;
            blocks.add(place(blocks, used, kind, pos));
            if (kind == Kind.HAMMER && random.nextInt(10) < 8 && weights.get(vocabulary.kinds.indexOf(Kind.CAMPFIRE)) > 0) {
                // A hammer only strikes with a campfire next to its anvil.
                Cell bed = pos.plus(Cell.ANVIL);
                List<Cell> around = new ArrayList<>(List.of(bed.plus(new Cell(1, 0, 0)), bed.plus(new Cell(-1, 0, 0)),
                        bed.plus(new Cell(0, 1, 0)), bed.plus(new Cell(0, 0, 1))));
                around.removeIf(cell -> !cell.inBounds() || used.contains(cell));
                if (!around.isEmpty()) blocks.add(place(blocks, used, Kind.CAMPFIRE, around.get(random.nextInt(around.size()))));
            }
        }
        if (blocks.isEmpty()) return null;

        var inventory = new ArrayList<Supply>();
        List<String> wanted = wantedItems(blocks);
        int stacks = 1 + random.nextInt(5);
        Set<Integer> slots = new HashSet<>();
        for (int i = 0; i < stacks; i++) {
            int slot = random.nextInt(9);
            if (!slots.add(slot)) continue;
            String item = random.nextInt(4) == 0 ? vocabulary.items.get(random.nextInt(vocabulary.items.size()))
                    : wanted.get(random.nextInt(wanted.size()));
            int max = Items.maxStack(item);
            int amount = max == 1 ? 1 : random.nextInt(10) == 0 ? 1 + random.nextInt(64) : 1 + random.nextInt(6);
            inventory.add(new Supply(slot, item, amount));
        }
        inventory.sort((a, b) -> Integer.compare(a.slot(), b.slot()));

        var targets = new ArrayList<String>();
        for (Block block : blocks) {
            targets.add(block.name());
            if (block.kind() == Kind.HAMMER) {
                targets.add(Program.anvil(block.name()));
                targets.add(Program.anvil(block.name()));
            }
        }
        var steps = new ArrayList<Step>();
        int stepCount = 2 + random.nextInt(11);
        int at = 1 + random.nextInt(10);
        for (int i = 0; i < stepCount; i++) {
            for (int retry = 0; retry < 12; retry++) {
                int next = at + gap();
                if (next > MAX_TICK) break;
                Step step = step(blocks, inventory, targets, next);
                steps.add(step);
                if (Model.evaluate(new Program(blocks, inventory, steps)).valid()) {
                    at = next;
                    break;
                }
                steps.removeLast();
            }
        }
        if (steps.isEmpty()) return null;
        return new Program(List.copyOf(blocks), List.copyOf(inventory), List.copyOf(steps));
    }

    private int gap() {
        int roll = random.nextInt(10);
        if (roll < 2) return 0;
        if (roll < 6) return 1 + random.nextInt(5);
        if (roll < 9) return 5 + random.nextInt(15);
        return 20 + random.nextInt(30);
    }

    private Step step(List<Block> blocks, List<Supply> inventory, List<String> targets, int at) {
        String target = targets.get(random.nextInt(targets.size()));
        Block owner = null;
        for (Block block : blocks) {
            if (target.equals(block.name()) || target.equals(Program.anvil(block.name()))) owner = block;
        }
        int roll = random.nextInt(100);
        String type;
        if (roll < 45) type = "use";
        else if (roll < 62) type = "sneak_use";
        else if (roll < 74) type = "break";
        else if (roll < 94) type = "save_reload";
        else type = "wait";
        if (type.equals("save_reload")) {
            Cell into = new Cell(random.nextInt(Cell.SIZE_X), random.nextInt(Cell.SIZE_Y), random.nextInt(Cell.SIZE_Z));
            return new Step(type, owner.name(), at, 0, into);
        }
        if (type.equals("wait")) return new Step(type, target, at, 0, null);
        return new Step(type, target, at, slot(owner.kind(), type, inventory), null);
    }

    /** Mostly a slot with an item that does something to this kind of block. */
    private int slot(Kind kind, String type, List<Supply> inventory) {
        if (random.nextInt(10) < 7) {
            List<Integer> useful = new ArrayList<>();
            for (Supply supply : inventory) {
                boolean fits = type.equals("break") ? supply.item().equals(Items.PICKAXE) : switch (kind) {
                    case ROASTER -> supply.item().equals(Items.CHALCOPYRITE) || supply.item().equals(Items.CHARCOAL)
                            || supply.item().equals(Items.COAL);
                    case BLOOMERY -> Items.FEEDS.contains(supply.item()) || supply.item().equals(Items.CHARCOAL);
                    case HAMMER -> supply.item().equals(Items.BLOOM);
                    case WATER_PUMP -> supply.item().equals(Items.GASKET);
                    case DUPE_BOX -> true;
                    default -> false;
                };
                if (fits) useful.add(supply.slot());
            }
            if (!useful.isEmpty() && random.nextInt(4) != 0) return useful.get(random.nextInt(useful.size()));
        }
        return random.nextInt(9);
    }

    private List<String> wantedItems(List<Block> blocks) {
        var wanted = new ArrayList<String>();
        wanted.add(Items.PICKAXE);
        for (Block block : blocks) {
            switch (block.kind()) {
                case ROASTER -> wanted.addAll(List.of(Items.CHALCOPYRITE, Items.CHARCOAL, Items.COAL));
                case BLOOMERY -> wanted.addAll(List.of(Items.MALACHITE, Items.NATIVE_COPPER, Items.DUST, Items.CHARCOAL));
                case HAMMER -> wanted.addAll(List.of(Items.BLOOM, Items.BLOOM));
                case WATER_PUMP -> wanted.add(Items.GASKET);
                case DUPE_BOX -> wanted.addAll(List.of(Items.CHARCOAL, Items.MALACHITE));
                default -> {
                }
            }
        }
        wanted.retainAll(vocabulary.items);
        if (wanted.isEmpty()) wanted.addAll(vocabulary.items);
        return wanted;
    }

    private Block place(List<Block> blocks, Set<Cell> used, Kind kind, Cell pos) {
        for (Cell offset : kind.footprint()) used.add(pos.plus(offset));
        return new Block("b" + blocks.size(), kind, pos);
    }

    private Cell freeCell(Kind kind, Set<Cell> used) {
        for (int tries = 0; tries < 30; tries++) {
            Cell pos = new Cell(random.nextInt(Cell.SIZE_X), random.nextInt(Cell.SIZE_Y), random.nextInt(Cell.SIZE_Z));
            boolean free = true;
            for (Cell offset : kind.footprint()) {
                Cell cell = pos.plus(offset);
                free &= cell.inBounds() && !used.contains(cell);
            }
            if (free) return pos;
        }
        return null;
    }

    private <T> T pick(List<T> options, List<Integer> weights) {
        int total = weights.stream().mapToInt(Integer::intValue).sum();
        int roll = random.nextInt(total);
        for (int i = 0; i < options.size(); i++) {
            roll -= weights.get(i);
            if (roll < 0) return options.get(i);
        }
        return options.getLast();
    }
}
