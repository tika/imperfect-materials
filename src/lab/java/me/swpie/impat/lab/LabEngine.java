package me.swpie.impat.lab;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.mojang.logging.LogUtils;
import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.lab.mixin.ServerConnectionListenerAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.players.NameAndId;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStartedEvent;
import net.neoforged.neoforge.event.server.ServerStoppingEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.resource.ResourcePackLoader;
import org.slf4j.Logger;

import java.io.IOException;
import java.lang.reflect.InvocationTargetException;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CompletionException;
import java.util.concurrent.ConcurrentHashMap;

/** Dedicated dev server control plane. Dispatch and engine state are confined to the server thread. */
@EventBusSubscriber(modid = "impmat_lab")
public final class LabEngine {
    static final Logger LOGGER = LogUtils.getLogger();
    private static final int MAX_TICKS = 100_000;
    private static volatile LabEngine running;
    private final DedicatedServer server;
    private final String gameAddress;
    private final LabSocket socket;
    private final LabEngineScenario scenarios;
    private final LabFrame frames;
    private final Set<CompletableFuture<JsonObject>> requests = ConcurrentHashMap.newKeySet();
    private volatile boolean closing;
    private TickWork ticks;
    private boolean reloading;

    private LabEngine(DedicatedServer server) throws IOException {
        this.server = server;
        this.scenarios = new LabEngineScenario(server);
        this.frames = new LabFrame(server);
        if (server.pauseWhenEmptySeconds() != 0) {
            throw new IOException("Set pause-when-empty-seconds=0 in the lab engine's server.properties");
        }
        if (Boolean.getBoolean("lab.engine.startFrozen")) {
            server.tickRateManager().setFrozen(true);
        }
        this.gameAddress = gameAddress(server);
        var path = Path.of("control", "lab.sock");
        this.socket = new LabSocket(path, this::request);
        LOGGER.info("Lab engine listening at {}", path.toAbsolutePath());
    }

    private static String gameAddress(DedicatedServer server) throws IOException {
        // The configured port can be zero, so read the address assigned by the OS.
        var listener = (ServerConnectionListenerAccessor) server.getConnection();
        for (var binding : listener.impmat$boundChannels()) {
            if (binding.channel().localAddress() instanceof InetSocketAddress address) {
                String host = address.getHostString();
                if (host.contains(":")) {
                    host = address.getAddress().isAnyLocalAddress() ? "[::1]" : "[" + host + "]";
                } else if (address.getAddress().isAnyLocalAddress()) {
                    host = "127.0.0.1";
                }
                return host + ":" + address.getPort();
            }
        }
        throw new IOException("Lab engine has no bound Minecraft TCP listener");
    }

    @SubscribeEvent
    static void started(ServerStartedEvent event) {
        if (!Boolean.getBoolean("lab.engine") || !(event.getServer() instanceof DedicatedServer server)) return;
        try {
            running = new LabEngine(server);
        } catch (IOException e) {
            throw new IllegalStateException("Cannot start lab engine", e);
        }
    }

    @SubscribeEvent
    static void stopping(ServerStoppingEvent event) {
        if (running == null || running.server != event.getServer()) return;
        running.closing = true;
        running.requests.forEach(reply -> reply.completeExceptionally(new IllegalStateException("Lab engine is stopping")));
        try {
            running.socket.close();
        } catch (IOException e) {
            LOGGER.warn("Cannot close lab socket", e);
        } finally {
            running = null;
        }
    }

    @SubscribeEvent
    static void postTick(ServerTickEvent.Post event) {
        if (running != null && running.server == event.getServer()) running.afterTick();
    }

    static void recording(String scenario, LabRecorder recorder) {
        if (running != null) running.scenarios.recording(scenario, recorder);
    }

    public static boolean allowsFramePlayer(DedicatedServer server, NameAndId player) {
        var engine = running;
        return engine != null && engine.server == server && engine.frames.allowsPlayer(player);
    }

    private JsonObject request(JsonObject request) {
        var reply = new CompletableFuture<JsonObject>();
        requests.add(reply);
        try {
            if (closing) throw new IllegalStateException("Lab engine is stopping");
            server.execute(() -> {
                try {
                    dispatch(request, reply);
                } catch (Exception | LinkageError e) {
                    reply.completeExceptionally(e);
                }
            });
            return reply.join();
        } finally {
            requests.remove(reply);
        }
    }

    private void dispatch(JsonObject request, CompletableFuture<JsonObject> reply) throws Exception {
        String command = string(request, "command");
        switch (command) {
            case "status" -> reply.complete(status());
            case "run" -> {
                requireIdleTicks();
                scenarios.start(string(request, "scenario"), bool(request, "wait", false), reply);
            }
            case "freeze" -> {
                requireIdleTicks();
                server.tickRateManager().setFrozen(bool(request, "enabled", true));
                reply.complete(status());
            }
            case "step", "sprint" -> startTicks(command, integer(request, "ticks", 1, MAX_TICKS), reply);
            case "block", "block_entity", "entity" -> {
                var level = request.has("dimension")
                        ? LabInspection.level(server, string(request, "dimension")) : server.overworld();
                if (command.equals("entity")) {
                    reply.complete(LabInspection.entity(level, string(request, "entity")));
                } else {
                    var pos = new BlockPos(integer(request, "x"), integer(request, "y"), integer(request, "z"));
                    reply.complete(LabInspection.block(level, pos, command.equals("block_entity")));
                }
            }
            case "timeline" -> reply.complete(scenarios.timeline(
                    request.has("offset") ? integer(request, "offset", 0, Integer.MAX_VALUE) : 0,
                    request.has("limit") ? integer(request, "limit", 1, 1000) : 100));
            case "reload" -> {
                requireIdleTicks();
                scenarios.requireInactive();
                reload(reply);
            }
            case "hotswap" -> {
                requireIdleTicks();
                scenarios.requireInactive();
                reply.complete(hotswap(request));
            }
            case "frame_begin" -> {
                requireIdleTicks();
                reply.complete(frames.begin(request, gameAddress));
            }
            case "frame_pose" -> reply.complete(frames.position(request));
            case "frame_end" -> reply.complete(frames.end(request));
            default -> throw new IllegalArgumentException("Unknown lab command: " + command);
        }
    }

    private JsonObject status() {
        var manager = server.tickRateManager();
        var result = new JsonObject();
        result.addProperty("game_time", server.overworld().getGameTime());
        result.addProperty("game_address", gameAddress);
        result.addProperty("frozen", manager.isFrozen());
        result.addProperty("stepping", manager.isSteppingForward());
        result.addProperty("sprinting", manager.isSprinting());
        result.addProperty("reloading", reloading);
        result.addProperty("java_vendor", System.getProperty("java.vendor"));
        result.add("scenario", scenarios.status());
        return result;
    }

    private void requireIdleTicks() {
        frames.requireIdle();
        var manager = server.tickRateManager();
        if (scenarios.isStarting()) throw new IllegalStateException("Wait for the scenario's arena to load");
        if (reloading || ticks != null || manager.isSprinting() || manager.isSteppingForward()) {
            throw new IllegalStateException("Wait for the current reload or tick operation to finish");
        }
    }

    private void startTicks(String command, int count, CompletableFuture<JsonObject> reply) {
        requireIdleTicks();
        var manager = server.tickRateManager();
        boolean sprint = command.equals("sprint");
        if (!sprint && !manager.isFrozen()) {
            throw new IllegalStateException("Freeze the world before stepping");
        }
        long start = server.overworld().getGameTime();
        // Vanilla checks runsNormally before the first sprint tick. Warm up a frozen world
        // with one step and count it toward the request, so there is no extra simulation tick.
        boolean warmUp = sprint && !manager.runsNormally();
        ticks = new TickWork(start, count, warmUp, reply);
        if (warmUp) {
            if (manager.isFrozen()) manager.stepGameIfPaused(1);
        } else if (sprint) {
            manager.requestGameToSprint(count);
        } else {
            manager.stepGameIfPaused(count);
        }
    }

    private void afterTick() {
        scenarios.afterTick();
        if (ticks == null) return;
        var manager = server.tickRateManager();
        long now = server.overworld().getGameTime();
        if (ticks.warmUp() && now == ticks.start() + 1 && ticks.count() > 1) {
            manager.requestGameToSprint(ticks.count() - 1);
            ticks = new TickWork(ticks.start(), ticks.count(), false, ticks.reply());
        }
        if (now >= ticks.start() + ticks.count() && !manager.isSprinting()) {
            var report = status();
            report.addProperty("advanced_ticks", ticks.count());
            report.addProperty("start_game_time", ticks.start());
            report.addProperty("end_game_time", ticks.start() + ticks.count());
            ticks.reply().complete(report);
            ticks = null;
        }
    }

    private record TickWork(long start, int count, boolean warmUp, CompletableFuture<JsonObject> reply) {
    }

    private void reload(CompletableFuture<JsonObject> reply) throws IOException {
        reloading = true;
        try {
            LabPoolEngine.refreshData();
            // Same pack discovery and ordering as /reload; keep the actual reload future so
            // the caller sees failures and the reply arrives after applying the new resources.
            var repository = server.getPackRepository();
            var current = repository.getSelectedIds();
            var selected = new ArrayList<>(current);
            repository.reload();
            var disabled = server.getWorldData().getDataConfiguration().dataPacks().getDisabled();
            for (String id : repository.getAvailableIds()) {
                if (!disabled.contains(id) && !selected.contains(id)) selected.add(id);
            }
            ResourcePackLoader.reorderNewlyDiscoveredPacks(selected, current, repository);
            server.reloadResources(selected).join();
        } finally {
            reloading = false;
        }
        reply.complete(status());
    }

    private static JsonObject hotswap(JsonObject request) throws Exception {
        JsonElement value = request.get("classes");
        if (value == null || !value.isJsonArray() || value.getAsJsonArray().isEmpty() || value.getAsJsonArray().size() > 64) {
            throw new IllegalArgumentException("Supply 1–64 fully qualified mod class names");
        }
        var directory = Path.of(System.getProperty("lab.engine.classes")).toRealPath();
        var replacements = new LinkedHashMap<String, byte[]>();
        var names = new JsonArray();
        for (JsonElement entry : value.getAsJsonArray()) {
            if (!entry.isJsonPrimitive() || !entry.getAsJsonPrimitive().isString()
                    || !entry.getAsString().matches("me\\.swpie\\.impat(?:\\.[\\w$]+)+")) {
                throw new IllegalArgumentException("Expected a class name in the me.swpie.impat package");
            }
            String name = entry.getAsString();
            if (replacements.containsKey(name)) throw new IllegalArgumentException("Duplicate class: " + name);
            Path compiled = directory.resolve(name.replace('.', '/') + ".class");
            if (!Files.isRegularFile(compiled)) throw new IllegalArgumentException("Missing compiled class: " + compiled);
            Path real = compiled.toRealPath();
            if (!real.startsWith(directory)) throw new IllegalArgumentException("Class is outside the build output: " + name);
            replacements.put(name, Files.readAllBytes(real));
            names.add(name);
        }
        try {
            Class<?> agent = Class.forName("impmat.labagent.HotSwapAgent", true, ClassLoader.getSystemClassLoader());
            agent.getMethod("redefine", ClassLoader.class, Map.class)
                    .invoke(null, ImperfectMaterials.class.getClassLoader(), replacements);
        } catch (InvocationTargetException e) {
            throw new IllegalStateException(message(e.getCause()), e.getCause());
        }
        var result = new JsonObject();
        result.add("redefined", names);
        result.addProperty("java_vendor", System.getProperty("java.vendor"));
        return result;
    }

    static String string(JsonObject object, String key) {
        var value = object.get(key);
        if (value == null || !value.isJsonPrimitive() || !value.getAsJsonPrimitive().isString() || value.getAsString().isBlank()) {
            throw new IllegalArgumentException("Expected a nonempty string for " + key);
        }
        return value.getAsString();
    }

    static int integer(JsonObject object, String key) {
        return integer(object, key, Integer.MIN_VALUE, Integer.MAX_VALUE);
    }

    static int integer(JsonObject object, String key, int min, int max) {
        var value = object.get(key);
        if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
            try {
                int number = value.getAsBigDecimal().intValueExact();
                if (number >= min && number <= max) return number;
            } catch (ArithmeticException | NumberFormatException ignored) {
            }
        }
        throw new IllegalArgumentException(key + " must be an integer between " + min + " and " + max);
    }

    private static boolean bool(JsonObject object, String key, boolean fallback) {
        var value = object.get(key);
        if (value == null) return fallback;
        if (!value.isJsonPrimitive() || !value.getAsJsonPrimitive().isBoolean()) {
            throw new IllegalArgumentException(key + " must be a boolean");
        }
        return value.getAsBoolean();
    }

    static String message(Throwable error) {
        if (error instanceof CompletionException && error.getCause() != null) return message(error.getCause());
        return error.getMessage() == null ? error.getClass().getSimpleName() : error.getMessage();
    }
}
