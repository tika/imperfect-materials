package me.swpie.impat.lab;

import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import me.swpie.impat.ImperfectMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.IllegalFormatException;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/** Records one scenario's world and players. Use and close it on the server thread. */
final class LabRecorder implements AutoCloseable, LabEffects.Listener {
    static final int SCHEMA_VERSION = 2;
    static final String BLOCK_UPDATE = "block_update";
    /** Extra vertical headroom above the arena so effects rising from tall multiblocks are still recorded. */
    private static final int EFFECT_HEADROOM = 2;
    private static final Map<String, String> EN_US = loadEnglish();

    private final ServerLevel level;
    private final BlockPos origin;
    private final BoundingBox bounds;
    private final BoundingBox effectBounds;
    private final long startTime;
    private final List<JsonObject> events = new ArrayList<>();
    private final Map<ServerPlayer, String> players = new IdentityHashMap<>();
    private final Map<BlockPos, BlockState> lastBlocks = new HashMap<>();
    private final Map<BlockPos, SavedEntity> lastEntities = new HashMap<>();
    private BlockPos actionPos;

    LabRecorder(ServerLevel level, BlockPos origin, BoundingBox bounds) {
        this.level = level;
        this.origin = origin.immutable();
        this.bounds = bounds;
        this.effectBounds = new BoundingBox(bounds.minX(), bounds.minY(), bounds.minZ(),
                bounds.maxX(), bounds.maxY() + EFFECT_HEADROOM, bounds.maxZ());
        this.startTime = level.getGameTime();
    }

    LabRecorder(ServerLevel level, BlockPos origin, AABB bounds) {
        this(level, origin, BoundingBox.fromCorners(BlockPos.containing(bounds.minX, bounds.minY, bounds.minZ),
                new BlockPos((int) Math.ceil(bounds.maxX) - 1, (int) Math.ceil(bounds.maxY) - 1, (int) Math.ceil(bounds.maxZ) - 1)));
    }

    void start() {
        LabEffects.start(this);
    }

    @Override
    public void close() {
        LabEffects.stop(this);
    }

    void trackPlayer(ServerPlayer player) {
        trackPlayer(player, player.getGameProfile().name());
    }

    void trackPlayer(ServerPlayer player, String name) {
        players.put(player, name);
    }

    int now() {
        return (int) (level.getGameTime() - startTime);
    }

    List<JsonObject> events() {
        return List.copyOf(events);
    }

    void action(String action) {
        event("action").addProperty("action", action);
    }

    void action(String action, BlockPos pos) {
        actionPos = pos.immutable();
        positionedEvent("action", pos.getX(), pos.getY(), pos.getZ()).addProperty("action", action);
    }

    void endAction() {
        actionPos = null;
    }

    /** Call once each scenario tick, after its player actions. */
    void snapshot() {
        for (BlockPos cursor : BlockPos.betweenClosed(bounds.minX(), bounds.minY(), bounds.minZ(),
                bounds.maxX(), bounds.maxY(), bounds.maxZ())) {
            BlockPos pos = cursor.immutable();
            BlockState state = level.getBlockState(pos);
            snapshotBlock(pos, state);
            snapshotEntity(pos, level.getChunkAt(pos).getBlockEntity(pos));
        }
    }

    private void snapshotBlock(BlockPos pos, BlockState state) {
        BlockState previous = state.isAir() ? lastBlocks.remove(pos) : lastBlocks.put(pos, state);
        if (previous == state || (previous == null && state.isAir())) return;

        describeBlock(positionedEvent("block_state", pos.getX(), pos.getY(), pos.getZ()), state);
    }

    private static void describeBlock(JsonObject event, BlockState state) {
        event.addProperty("block", BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
        JsonObject properties = new JsonObject();
        state.getProperties().stream().sorted(Comparator.comparing(Property::getName))
                .forEach(property -> properties.addProperty(property.getName(), propertyValue(state, property)));
        event.add("properties", properties);
    }

    private static <T extends Comparable<T>> String propertyValue(BlockState state, Property<T> property) {
        return property.getName(state.getValue(property));
    }

    private void snapshotEntity(BlockPos pos, BlockEntity entity) {
        SavedEntity current = entity == null ? null
                : new SavedEntity(entity.getType(), entity.saveWithoutMetadata(level.registryAccess()).copy());
        SavedEntity previous = current == null ? lastEntities.remove(pos) : lastEntities.put(pos, current);
        if (Objects.equals(previous, current)) return;

        JsonObject event = positionedEvent("block_entity", pos.getX(), pos.getY(), pos.getZ());
        BlockEntityType<?> type = current != null ? current.type() : previous.type();
        event.addProperty("block_entity", BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type).toString());
        if (current == null) {
            event.add("nbt", JsonNull.INSTANCE);
        } else {
            event.addProperty("nbt", current.data().toString());
        }
    }

    @Override
    public void sound(ServerLevel sourceLevel, ServerPlayer recipient, double x, double y, double z,
                      SoundEvent sound, SoundSource source, float volume, float pitch) {
        if (!contains(sourceLevel, x, y, z) || (recipient != null && !players.containsKey(recipient))) return;
        JsonObject event = positionedEvent("sound", x, y, z);
        event.addProperty("sound", sound.location().toString());
        event.addProperty("source", source.getName());
        event.addProperty("volume", volume);
        event.addProperty("pitch", pitch);
        if (recipient != null) event.addProperty("player", players.get(recipient));
    }

    @Override
    public void particles(ServerLevel sourceLevel, ServerPlayer recipient, ParticleOptions particle, double x, double y, double z, int count) {
        if (!contains(sourceLevel, x, y, z) || (recipient != null && !players.containsKey(recipient))) return;
        JsonObject event = positionedEvent("particles", x, y, z);
        event.addProperty("particle", BuiltInRegistries.PARTICLE_TYPE.getKey(particle.getType()).toString());
        event.addProperty("count", count);
        if (recipient != null) event.addProperty("player", players.get(recipient));
    }

    @Override
    public void overlay(ServerPlayer player, Component message) {
        if (player.level() != level || !players.containsKey(player)) return;
        JsonObject event = actionPos == null ? event("overlay")
                : positionedEvent("overlay", actionPos.getX(), actionPos.getY(), actionPos.getZ());
        event.addProperty("player", players.get(player));
        event.addProperty("key", message.getContents() instanceof TranslatableContents t ? t.getKey() : null);
        event.addProperty("text", english(message));
    }

    @Override
    public void blockUpdate(ServerPlayer player, BlockPos pos, BlockState state, String packet) {
        if (!tracksBlockUpdate(player, pos)) return;
        describeBlock(blockPacketEvent(player, pos, packet), state);
    }

    @Override
    public void blockEntityUpdate(ServerPlayer player, BlockPos pos, BlockEntityType<?> type, CompoundTag tag) {
        if (!tracksBlockUpdate(player, pos)) return;
        JsonObject event = blockPacketEvent(player, pos, "block_entity_data");
        event.addProperty("block_entity", BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(type).toString());
        event.addProperty("nbt", tag.toString());
    }

    private boolean tracksBlockUpdate(ServerPlayer player, BlockPos pos) {
        return player.level() == level && players.containsKey(player) && bounds.isInside(pos);
    }

    private JsonObject blockPacketEvent(ServerPlayer player, BlockPos pos, String packet) {
        JsonObject event = positionedEvent(BLOCK_UPDATE, pos.getX(), pos.getY(), pos.getZ());
        event.addProperty("packet", packet);
        event.addProperty("player", players.get(player));
        return event;
    }

    private boolean contains(ServerLevel sourceLevel, double x, double y, double z) {
        return sourceLevel == level && effectBounds.isInside(BlockPos.containing(x, y, z));
    }

    private JsonObject positionedEvent(String type, double x, double y, double z) {
        JsonObject event = event(type);
        JsonArray pos = new JsonArray();
        pos.add(round(x - origin.getX()));
        pos.add(round(y - origin.getY()));
        pos.add(round(z - origin.getZ()));
        event.add("pos", pos);
        return event;
    }

    private JsonObject event(String type) {
        JsonObject event = new JsonObject();
        event.addProperty("schema_version", SCHEMA_VERSION);
        event.addProperty("tick", now());
        event.addProperty("type", type);
        events.add(event);
        return event;
    }

    void write(Path file) {
        try {
            if (file.getParent() != null) Files.createDirectories(file.getParent());
            Files.write(file, events.stream().map(JsonObject::toString).toList(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    static double round(double value) {
        return Math.round(value * 1000.0) / 1000.0;
    }

    /** Resolves action-bar text using the mod's English translations and vanilla's language fallback. */
    private static String english(Component message) {
        StringBuilder text = new StringBuilder();
        if (message.getContents() instanceof TranslatableContents translatable) {
            String key = translatable.getKey();
            String fallback = translatable.getFallback() != null ? translatable.getFallback() : key;
            String pattern = EN_US.getOrDefault(key, Language.getInstance().getOrDefault(key, fallback));
            Object[] args = translatable.getArgs().clone();
            for (int i = 0; i < args.length; i++) {
                if (args[i] instanceof Component component) args[i] = english(component);
            }
            try {
                text.append(String.format(Locale.ROOT, pattern, args));
            } catch (IllegalFormatException ignored) {
                text.append(pattern);
            }
        } else {
            message.getContents().visit(part -> {
                text.append(part);
                return Optional.empty();
            });
        }
        message.getSiblings().forEach(sibling -> text.append(english(sibling)));
        return text.toString();
    }

    private static Map<String, String> loadEnglish() {
        var stream = ImperfectMaterials.class.getResourceAsStream("/assets/impmat/lang/en_us.json");
        if (stream == null) throw new IllegalStateException("en_us.json not on the classpath");
        try (var reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            Map<String, String> lang = new HashMap<>();
            JsonParser.parseReader(reader).getAsJsonObject().entrySet()
                    .forEach(entry -> lang.put(entry.getKey(), entry.getValue().getAsString()));
            return lang;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private record SavedEntity(BlockEntityType<?> type, CompoundTag data) {
    }
}
