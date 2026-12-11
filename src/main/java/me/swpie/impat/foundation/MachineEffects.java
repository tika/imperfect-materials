package me.swpie.impat.foundation;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import org.jspecify.annotations.Nullable;

/**
 * The one door machines use for sounds, particles and overlay messages,
 * so a test harness can watch them without patching the game.
 */
public final class MachineEffects {
    public interface Listener {
        void sound(ServerLevel level, BlockPos pos, SoundEvent sound);

        void particles(ServerLevel level, ParticleOptions particle, double x, double y, double z, int count);

        void overlay(ServerPlayer player, Component message);
    }

    private static @Nullable Listener listener;

    private MachineEffects() {
    }

    public static void setListener(@Nullable Listener newListener) {
        listener = newListener;
    }

    public static void playSound(ServerLevel level, BlockPos pos, SoundEvent sound, SoundSource source, float volume, float pitch) {
        level.playSound(null, pos, sound, source, volume, pitch);
        if (listener != null) listener.sound(level, pos, sound);
    }

    public static void sendParticles(ServerLevel level, ParticleOptions particle, double x, double y, double z,
                                     int count, double xDist, double yDist, double zDist, double speed) {
        level.sendParticles(particle, x, y, z, count, xDist, yDist, zDist, speed);
        if (listener != null) listener.particles(level, particle, x, y, z, count);
    }

    public static void sendOverlayMessage(ServerPlayer player, Component message) {
        player.sendOverlayMessage(message);
        if (listener != null) listener.overlay(player, message);
    }
}
