package me.swpie.impat.foundation.utils;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

/**
 * Real-world blackbody / incandescent flame color mapping for temperatures in degrees Celsius.
 */
public final class ThermalColors {
    private ThermalColors() {}

    public static int colorFor(int celsius) {
        if (celsius < 200)  return 0xB8C4D0; // Ambient / cool metal
        if (celsius < 550)  return 0xE8B85C; // Tempering / vulcanization amber
        if (celsius < 800)  return 0xD94A38; // Dull cherry red
        if (celsius < 1050) return 0xF27935; // Bright forge orange
        if (celsius < 1300) return 0xFFD257; // Molten yellow-gold (Cu/Bronze/Brass)
        if (celsius < 1500) return 0xFFF4C4; // Bright straw-white
        return 0xD6F4FF;                     // Incandescent blue-white (Blast / H2)
    }

    public static MutableComponent format(int celsius) {
        return Component.literal(celsius + "°C").withColor(colorFor(celsius));
    }
}
