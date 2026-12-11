package me.swpie.impat.lab;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundBundlePacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSetActionBarTextPacket;
import net.minecraft.network.protocol.game.ClientboundSoundEntityPacket;
import net.minecraft.network.protocol.game.ClientboundSoundPacket;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Consumer;

/** Dispatches the lab mixin callbacks to recordings active on the server thread. */
public final class LabEffects {
    interface Listener {
        void sound(ServerLevel level, ServerPlayer recipient, double x, double y, double z,
                   SoundEvent sound, SoundSource source, float volume, float pitch);

        void particles(ServerLevel level, ServerPlayer recipient, ParticleOptions particle, double x, double y, double z, int count);

        void overlay(ServerPlayer player, Component message);

        void blockUpdate(ServerPlayer player, BlockPos pos, BlockState state, String packet);

        void blockEntityUpdate(ServerPlayer player, BlockPos pos, BlockEntityType<?> type, CompoundTag tag);
    }

    private static final ThreadLocal<Set<Listener>> RECORDINGS = new ThreadLocal<>();
    private static final ThreadLocal<Set<Packet<?>>> BROADCAST_SOUNDS = new ThreadLocal<>();

    private static final Map<ServerPlayer, List<Consumer<Packet<?>>>> PACKET_OBSERVERS = new ConcurrentHashMap<>();

    private LabEffects() {
    }

    /**
     * Delivers every clientbound game packet sent to one player, bundles unpacked, in send order.
     * Returns the action that stops the delivery.
     */
    public static Runnable observePackets(ServerPlayer player, Consumer<Packet<?>> observer) {
        PACKET_OBSERVERS.computeIfAbsent(player, ignored -> new CopyOnWriteArrayList<>()).add(observer);
        return () -> PACKET_OBSERVERS.computeIfPresent(player, (ignored, observers) -> {
            observers.remove(observer);
            return observers.isEmpty() ? null : observers;
        });
    }

    static void start(Listener listener) {
        Set<Listener> recordings = RECORDINGS.get();
        if (recordings == null) {
            recordings = new LinkedHashSet<>();
            RECORDINGS.set(recordings);
            BROADCAST_SOUNDS.set(Collections.newSetFromMap(new WeakHashMap<>()));
        }
        recordings.add(listener);
    }

    static void stop(Listener listener) {
        Set<Listener> recordings = RECORDINGS.get();
        if (recordings == null) return;
        recordings.remove(listener);
        if (recordings.isEmpty()) {
            RECORDINGS.remove();
            BROADCAST_SOUNDS.remove();
        }
    }

    public static void broadcastSound(ServerLevel level, double x, double y, double z, Packet<?> packet) {
        Set<Listener> recordings = RECORDINGS.get();
        if (recordings == null) return;
        // The same packet may later be seen by several connection hooks.
        BROADCAST_SOUNDS.get().add(packet);
        if (packet instanceof ClientboundSoundPacket sound) {
            sound(level, null, x, y, z, sound.getSound().value(), sound.getSource(), sound.getVolume(), sound.getPitch());
        } else if (packet instanceof ClientboundSoundEntityPacket sound) {
            sound(level, null, x, y, z, sound.getSound().value(), sound.getSource(), sound.getVolume(), sound.getPitch());
        }
    }

    public static void playerPacket(ServerPlayer player, Packet<?> packet) {
        if (!(packet instanceof ClientboundBundlePacket)) {
            var observers = PACKET_OBSERVERS.get(player);
            if (observers != null) observers.forEach(observer -> observer.accept(packet));
        }
        Set<Listener> recordings = RECORDINGS.get();
        if (recordings == null) {
            if (packet instanceof ClientboundBundlePacket bundle) bundle.subPackets().forEach(subPacket -> playerPacket(player, subPacket));
            return;
        }
        switch (packet) {
            case ClientboundSystemChatPacket chat when chat.overlay() ->
                    recordings.forEach(listener -> listener.overlay(player, chat.content()));
            case ClientboundSetActionBarTextPacket actionBar ->
                    recordings.forEach(listener -> listener.overlay(player, actionBar.text()));
            case ClientboundSoundPacket ignored -> playerSound(player, packet);
            case ClientboundSoundEntityPacket ignored -> playerSound(player, packet);
            case ClientboundBlockUpdatePacket update -> recordings.forEach(listener ->
                    listener.blockUpdate(player, update.getPos(), update.getBlockState(), "block_update"));
            case ClientboundSectionBlocksUpdatePacket section -> section.runUpdates((pos, state) ->
                    recordings.forEach(listener -> listener.blockUpdate(player, pos, state, "section_blocks_update")));
            case ClientboundBlockEntityDataPacket update -> recordings.forEach(listener ->
                    listener.blockEntityUpdate(player, update.getPos(), update.getType(), update.getTag()));
            case ClientboundBundlePacket bundle -> bundle.subPackets().forEach(subPacket -> playerPacket(player, subPacket));
            default -> {
            }
        }
    }

    private static void playerSound(ServerPlayer player, Packet<?> packet) {
        Set<Packet<?>> broadcasts = BROADCAST_SOUNDS.get();
        if (broadcasts == null || broadcasts.contains(packet)) return;
        ServerLevel level = player.level();
        if (packet instanceof ClientboundSoundPacket sound) {
            sound(level, player, sound.getX(), sound.getY(), sound.getZ(), sound.getSound().value(),
                    sound.getSource(), sound.getVolume(), sound.getPitch());
        } else if (packet instanceof ClientboundSoundEntityPacket sound) {
            var entity = level.getEntity(sound.getId());
            if (entity != null) {
                sound(level, player, entity.getX(), entity.getY(), entity.getZ(), sound.getSound().value(),
                        sound.getSource(), sound.getVolume(), sound.getPitch());
            }
        }
    }

    private static void sound(ServerLevel level, ServerPlayer recipient, double x, double y, double z,
                              SoundEvent sound, SoundSource source, float volume, float pitch) {
        for (Listener listener : RECORDINGS.get()) listener.sound(level, recipient, x, y, z, sound, source, volume, pitch);
    }

    public static void particles(ServerLevel level, ServerPlayer recipient, ParticleOptions particle, double x, double y, double z, int count) {
        Set<Listener> recordings = RECORDINGS.get();
        if (recordings == null) return;
        for (Listener listener : recordings) listener.particles(level, recipient, particle, x, y, z, count);
    }
}
