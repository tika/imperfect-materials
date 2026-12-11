package me.swpie.impat.lab;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import me.swpie.impat.foundation.MachineEffects;
import me.swpie.impat.foundation.block.CopperFurnaceBlock;
import me.swpie.impat.foundation.block.CopperFurnaceEntity;
import me.swpie.impat.sim.Furnace;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.level.block.state.BlockState;

import java.io.IOException;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Records what happens to tracked machines, tick by tick, as timeline v1 events.
 * Positions are relative to the machine's base block so runs compare across test placements.
 */
final class Recorder implements MachineEffects.Listener {
    static final int SCHEMA_VERSION = 1;
    private static final Map<String, String> EN_US = loadEnglish();

    private final ServerLevel level;
    private final long startTime;
    private final Map<String, BlockPos> machines = new LinkedHashMap<>();
    private final Map<String, JsonObject> lastSeen = new HashMap<>();
    private final List<JsonObject> events = new ArrayList<>();
    private String actingOn;

    Recorder(ServerLevel level) {
        this.level = level;
        this.startTime = level.getGameTime();
    }

    int now() {
        return (int) (level.getGameTime() - startTime);
    }

    List<JsonObject> events() {
        return events;
    }

    void track(String machine, BlockPos base) {
        machines.put(machine, base);
    }

    /** Records a driver action; overlay messages that follow belong to this machine. */
    void action(String machine, String action) {
        actingOn = machine;
        JsonObject event = event(machine, "action");
        event.addProperty("action", action);
    }

    /** Emits block state and block entity events for every tracked machine whose state changed. */
    void snapshot() {
        machines.forEach((machine, base) -> {
            BlockState state = level.getBlockState(base);
            JsonObject blockState = new JsonObject();
            blockState.addProperty("lit", state.getOptionalValue(CopperFurnaceBlock.LIT).orElse(false));
            blockState.addProperty("ready", state.getOptionalValue(CopperFurnaceBlock.READY).orElse(false));
            emitIfChanged(machine, "block_state", blockState);

            if (level.getBlockEntity(base) instanceof CopperFurnaceEntity entity) {
                Furnace furnace = entity.furnace();
                JsonObject fields = new JsonObject();
                fields.addProperty("remaining_ticks", furnace.remainingTicks());
                fields.addProperty("draft_ticks", furnace.draftTicks());
                fields.addProperty("charge", furnace.charge() == null ? null : furnace.charge().name().toLowerCase(Locale.ROOT));
                fields.addProperty("output", furnace.output() == null ? null : furnace.output().kind().name().toLowerCase(Locale.ROOT));
                fields.addProperty("output_purity", furnace.output() == null ? null : furnace.output().purity());
                emitIfChanged(machine, "block_entity", fields);
            }
        });
    }

    private void emitIfChanged(String machine, String type, JsonObject fields) {
        if (fields.equals(lastSeen.put(machine + "/" + type, fields))) return;
        JsonObject event = event(machine, type);
        fields.entrySet().forEach(entry -> event.add(entry.getKey(), entry.getValue()));
    }

    @Override
    public void sound(ServerLevel soundLevel, BlockPos pos, SoundEvent sound) {
        String machine = machineAt(soundLevel, pos.getX(), pos.getZ());
        if (machine == null) return;
        JsonObject event = event(machine, "sound");
        event.addProperty("sound", sound.location().toString());
        event.add("pos", relative(machine, pos.getX(), pos.getY(), pos.getZ()));
    }

    @Override
    public void particles(ServerLevel particleLevel, ParticleOptions particle, double x, double y, double z, int count) {
        String machine = machineAt(particleLevel, x, z);
        if (machine == null) return;
        JsonObject event = event(machine, "particles");
        event.addProperty("particle", Objects.requireNonNull(BuiltInRegistries.PARTICLE_TYPE.getKey(particle.getType())).toString());
        event.addProperty("count", count);
        event.add("pos", relative(machine, x, y, z));
    }

    @Override
    public void overlay(ServerPlayer player, Component message) {
        if (actingOn == null || player.level() != level) return;
        JsonObject event = event(actingOn, "overlay");
        event.addProperty("key", message.getContents() instanceof TranslatableContents t ? t.getKey() : null);
        event.addProperty("text", english(message));
    }

    private String machineAt(ServerLevel at, double x, double z) {
        if (at != level) return null;
        for (var entry : machines.entrySet()) {
            BlockPos base = entry.getValue();
            if (Math.floor(x) == base.getX() && Math.floor(z) == base.getZ()) return entry.getKey();
        }
        return null;
    }

    private JsonArray relative(String machine, double x, double y, double z) {
        BlockPos base = machines.get(machine);
        JsonArray pos = new JsonArray();
        pos.add(round(x - base.getX()));
        pos.add(round(y - base.getY()));
        pos.add(round(z - base.getZ()));
        return pos;
    }

    private static double round(double value) {
        return Math.round(value * 1000.0) / 1000.0;
    }

    private JsonObject event(String machine, String type) {
        JsonObject event = new JsonObject();
        event.addProperty("schema_version", SCHEMA_VERSION);
        event.addProperty("tick", now());
        event.addProperty("machine", machine);
        event.addProperty("type", type);
        events.add(event);
        return event;
    }

    void write(Path file) {
        try {
            Files.createDirectories(file.getParent());
            Files.write(file, events.stream().map(JsonObject::toString).toList(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Resolves a message the way an English client shows it, using the mod's en_us.json. */
    static String english(Component message) {
        StringBuilder text = new StringBuilder();
        if (message.getContents() instanceof TranslatableContents translatable) {
            String key = translatable.getKey();
            String fallback = translatable.getFallback() != null ? translatable.getFallback() : key;
            String pattern = EN_US.getOrDefault(key, Language.getInstance().getOrDefault(key, fallback));
            Object[] args = translatable.getArgs().clone();
            for (int i = 0; i < args.length; i++) {
                if (args[i] instanceof Component component) args[i] = english(component);
            }
            text.append(String.format(Locale.ROOT, pattern, args));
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
        var stream = Recorder.class.getResourceAsStream("/assets/impmat/lang/en_us.json");
        if (stream == null) throw new IllegalStateException("en_us.json not on the classpath");
        try (Reader reader = new InputStreamReader(stream, StandardCharsets.UTF_8)) {
            Map<String, String> lang = new HashMap<>();
            JsonParser.parseReader(reader).getAsJsonObject().entrySet()
                    .forEach(entry -> lang.put(entry.getKey(), entry.getValue().getAsString()));
            return lang;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
