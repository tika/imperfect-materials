package me.swpie.impat.foundation.loot;

import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;
import net.minecraft.world.level.levelgen.RandomSupport;

/** Samples mineral pockets without changing vanilla ore placement. */
public final class OreDeposit {
    private static final long COPPER_RICHNESS_SALT = 0x9E3779B97F4A7C15L;
    private static final long COPPER_MINERAL_SALT = 0xD1B54A32D192ED03L;

    private OreDeposit() {}

    // Position alone lets both sides resolve the same pocket without sending the world seed.
    public static boolean isRichCopper(BlockPos pos) {
        return sample(COPPER_RICHNESS_SALT, pos, 12) >= 0.60F;
    }

    static float copperMineralogy(long seed, BlockPos pos) {
        return sample(seed ^ COPPER_MINERAL_SALT, pos, 20);
    }

    private static float sample(long seed, BlockPos pos, int spacing) {
        int x = Math.floorDiv(pos.getX(), spacing);
        int y = Math.floorDiv(pos.getY(), spacing);
        int z = Math.floorDiv(pos.getZ(), spacing);
        float dx = Mth.smoothstep((float) Math.floorMod(pos.getX(), spacing) / spacing);
        float dy = Mth.smoothstep((float) Math.floorMod(pos.getY(), spacing) / spacing);
        float dz = Mth.smoothstep((float) Math.floorMod(pos.getZ(), spacing) / spacing);
        return Mth.lerp3(dx, dy, dz,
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
