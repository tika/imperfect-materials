package me.swpie.impat.lab.fuzz;

import java.util.List;

/** The block vocabulary of generated scenarios, with what the model needs to know about each block. */
enum Kind {
    ASSAY("impmat:assay_block", false, false, List.of()),
    ROASTER("impmat:roasting_oven", true, true, List.of("charge", "output")),
    BLOOMERY("impmat:bloomery_brick", true, true, List.of("charge", "output")),
    /** A trip hammer: the crank at the block's position and its anvil one block south, declared as {@code <name>_anvil}. */
    HAMMER("impmat:trip_hammer", true, true, List.of("workpiece")),
    WATERWHEEL("impmat:waterwheel", true, true, List.of()),
    WATER_PUMP("impmat:water_pump", true, true, List.of("gasket")),
    CHEST("minecraft:chest", true, false, List.of()),
    BARREL("minecraft:barrel", true, false, List.of()),
    /** Heat for trip hammers. Never broken, so a hammer's heat source is fixed for the whole run. */
    CAMPFIRE("minecraft:campfire", true, false, List.of()),
    /** Planted bug for the harness self-test; registered by the lab mod only in fuzz runs. */
    DUPE_BOX("impmat_lab:dupe_box", true, false, List.of("stored"));

    final String block;
    final boolean blockEntity;
    /** Drops its item only to a pickaxe ({@code requiresCorrectToolForDrops}). */
    final boolean needsPickaxe;
    final List<String> itemFields;

    Kind(String block, boolean blockEntity, boolean needsPickaxe, List<String> itemFields) {
        this.block = block;
        this.blockEntity = blockEntity;
        this.needsPickaxe = needsPickaxe;
        this.itemFields = itemFields;
    }

    /** Cells a block of this kind occupies, relative to its position. */
    List<Cell> footprint() {
        return switch (this) {
            case BLOOMERY -> List.of(Cell.ZERO, new Cell(0, 1, 0));
            case HAMMER -> List.of(Cell.ZERO, Cell.ANVIL);
            default -> List.of(Cell.ZERO);
        };
    }

    /** The item a broken block of this kind drops, or null. */
    String drop(String held) {
        return switch (this) {
            case DUPE_BOX, CAMPFIRE -> null;
            default -> !needsPickaxe || Items.PICKAXE.equals(held) ? block : null;
        };
    }

    /** A relative or absolute block position inside a scenario. */
    record Cell(int x, int y, int z) {
        static final Cell ZERO = new Cell(0, 0, 0);
        /** Where a trip hammer's anvil sits relative to its crank (facing north, so the anvil is south). */
        static final Cell ANVIL = new Cell(0, 0, 1);
        static final int SIZE_X = 5;
        static final int SIZE_Y = 4;
        static final int SIZE_Z = 3;

        Cell plus(Cell other) {
            return new Cell(x + other.x, y + other.y, z + other.z);
        }

        Cell minus(Cell other) {
            return new Cell(x - other.x, y - other.y, z - other.z);
        }

        boolean inBounds() {
            return x >= 0 && x < SIZE_X && y >= 0 && y < SIZE_Y && z >= 0 && z < SIZE_Z;
        }

        boolean adjacent(Cell other) {
            return Math.abs(x - other.x) + Math.abs(y - other.y) + Math.abs(z - other.z) == 1;
        }
    }

    /** Item ids used by the generator. */
    static final class Items {
        static final String PICKAXE = "minecraft:iron_pickaxe";
        static final String CHARCOAL = "minecraft:charcoal";
        static final String COAL = "minecraft:coal";
        static final String MALACHITE = "impmat:raw_malachite";
        static final String CHALCOPYRITE = "impmat:raw_chalcopyrite";
        static final String NATIVE_COPPER = "impmat:raw_native_copper";
        static final String DUST = "impmat:roasted_copper_dust";
        static final String BLOOM = "impmat:copper_bloom";
        static final String INGOT = "impmat:copper_ingot";
        static final String GASKET = "impmat:rubber_gasket";
        static final List<String> FEEDS = List.of(MALACHITE, CHALCOPYRITE, NATIVE_COPPER, DUST);

        private Items() {
        }

        static int maxStack(String item) {
            return item.equals(PICKAXE) ? 1 : 64;
        }
    }
}
