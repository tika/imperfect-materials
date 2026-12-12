package me.swpie.impat.foundation.loot;

import me.swpie.impat.ImperfectMaterials;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.jspecify.annotations.Nullable;

import java.util.function.Supplier;
import net.minecraft.world.level.levelgen.RandomSupport;

/** Samples mineral pockets without changing vanilla ore placement. */
public final class OreDeposit {
    public enum Type {
        COPPER(0x9E3779B97F4A7C15L, () -> Items.RAW_COPPER),
        IRON(0xA0761D6478BD642FL, () -> Items.RAW_IRON),
        GOLD(0xE7037ED1A0B428DBL, () -> Items.RAW_GOLD),
        ZINC(0x8EBC6AF09C88C6E3L, ImperfectMaterials.RAW_ZINC),
        TIN(0x589965CC75374CC3L, ImperfectMaterials.RAW_TIN);

        private final long salt;
        private final Supplier<? extends Item> raw;

        Type(long salt, Supplier<? extends Item> raw) {
            this.salt = salt;
            this.raw = raw;
        }

        // The client and server can agree without exposing the world seed.
        public boolean isRich(BlockPos pos) {
            return sample(salt, pos, 12) >= 0.60F;
        }

        Item raw() {
            return raw.get();
        }
    }

    private static final long COPPER_MINERAL_SALT = 0xD1B54A32D192ED03L;

    private OreDeposit() {}

    public static @Nullable Type typeOf(BlockState state) {
        if (state.is(Blocks.COPPER_ORE) || state.is(Blocks.DEEPSLATE_COPPER_ORE)) return Type.COPPER;
        if (state.is(Blocks.IRON_ORE) || state.is(Blocks.DEEPSLATE_IRON_ORE)) return Type.IRON;
        if (state.is(Blocks.GOLD_ORE) || state.is(Blocks.DEEPSLATE_GOLD_ORE)) return Type.GOLD;
        if (state.is(ImperfectMaterials.ZINC_ORE.get()) || state.is(ImperfectMaterials.DEEPSLATE_ZINC_ORE.get())) return Type.ZINC;
        if (state.is(ImperfectMaterials.TIN_ORE.get())) return Type.TIN;
        return null;
    }

    static float copperMineralogy(long seed, BlockPos pos) {
        return sample(seed ^ COPPER_MINERAL_SALT, pos, 20);
    }

    private static float sample(long seed, BlockPos pos, int spacing) {
        int x = Math.floorDiv(pos.getX(), spacing);
        int y = Math.floorDiv(pos.getY(), spacing);
        int z = Math.floorDiv(pos.getZ(), spacing);
        float dx = (float) Mth.smoothstep((float) Math.floorMod(pos.getX(), spacing) / spacing);
        float dy = (float) Mth.smoothstep((float) Math.floorMod(pos.getY(), spacing) / spacing);
        float dz = (float) Mth.smoothstep((float) Math.floorMod(pos.getZ(), spacing) / spacing);
        return (float) Mth.lerp3(dx, dy, dz,
                point(seed, x, y, z), point(seed, x + 1, y, z),
                point(seed, x, y + 1, z), point(seed, x + 1, y + 1, z),
                point(seed, x, y, z + 1), point(seed, x + 1, y, z + 1),
                point(seed, x, y + 1, z + 1), point(seed, x + 1, y + 1, z + 1));
    }

    private static float point(long seed, int x, int y, int z) {
        long hash = RandomSupport.mixStafford13(seed ^ BlockPos.asLong(x, y, z));
        return (hash >>> 40) * 0x1.0p-24F;
    }
}
