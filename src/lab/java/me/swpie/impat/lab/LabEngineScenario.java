package me.swpie.impat.lab;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import it.unimi.dsi.fastutil.longs.LongArraySet;
import it.unimi.dsi.fastutil.longs.LongSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestRunner;
import net.minecraft.gametest.framework.GameTestTicker;
import net.minecraft.gametest.framework.RetryOptions;
import net.minecraft.gametest.framework.StructureGridSpawner;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.util.List;
import java.util.concurrent.CompletableFuture;

/** Runs one registered GameTest at a time in the dedicated engine world's reserved arena. */
final class LabEngineScenario {
    private final MinecraftServer server;
    private Run latest;
    private boolean cleanedUp;
    private boolean starting;
    private LabRecorder recorder;

    LabEngineScenario(MinecraftServer server) {
        this.server = server;
    }

    boolean isStarting() {
        return starting;
    }

    void requireInactive() {
        if (starting || latest != null && !latest.info().isDone()) {
            throw new IllegalStateException("A scenario is already running");
        }
    }

    void start(String name, boolean wait, CompletableFuture<JsonObject> reply) throws IOException {
        requireInactive();
        if (!name.matches("[a-z0-9_-]+(/[a-z0-9_-]+)?")) {
            throw new IllegalArgumentException("Expected a Lab scenario filename without .json, or <scenario>/<probe>");
        }
        if (wait && server.tickRateManager().isFrozen()) {
            throw new IllegalStateException("The world is frozen; start without wait and use step or sprint");
        }
        var test = server.registryAccess().lookupOrThrow(Registries.TEST_INSTANCE)
                .get(Identifier.fromNamespaceAndPath("impmat", name))
                .orElseThrow(() -> new IllegalArgumentException("Unknown Lab scenario: " + name));
        var level = server.getLevel(test.value().dimension());
        if (level == null) throw new IllegalStateException("Scenario dimension is unavailable");
        var info = new GameTestInfo(test, Rotation.NONE, level, RetryOptions.noRetries());
        var previouslyForced = new LongArraySet(level.getForceLoadedChunks());
        var arena = new BlockPos(0, level.getMinY() + 12, 0);
        var path = Reference.runDir(name).resolve("timeline.jsonl");
        var previousTimeline = Files.isRegularFile(path) ? Files.getLastModifiedTime(path) : null;
        starting = true;
        try {
            GameTestTicker.SINGLETON.clear();
            GameTestRunner.Builder.fromInfo(List.of(info), server)
                    .newStructureSpawner(new StructureGridSpawner(dimension -> arena, 1, false))
                    .build()
                    .start();
            // Check the placement succeeded before registering a run that nobody could finish.
            info.getTestOrigin();
        } catch (RuntimeException e) {
            GameTestTicker.SINGLETON.clear();
            restoreForcedChunks(info, previouslyForced);
            throw e;
        } finally {
            starting = false;
        }
        latest = new Run(name, info, previouslyForced, path, previousTimeline, wait ? reply : null);
        cleanedUp = false;
        if (!wait) reply.complete(status().getAsJsonObject());
    }

    void afterTick() {
        if (latest == null || !latest.info().isDone() || cleanedUp) return;
        cleanedUp = true;
        recorder = null;
        GameTestTicker.SINGLETON.clear();
        restoreForcedChunks(latest.info(), latest.previouslyForced());
        if (latest.reply() != null) latest.reply().complete(status().getAsJsonObject());
    }

    void recording(String scenario, LabRecorder activeRecorder) {
        if (latest != null && !latest.info().isDone() && latest.name().equals(scenario)) {
            recorder = activeRecorder;
        }
    }

    private static void restoreForcedChunks(GameTestInfo info, LongSet previous) {
        // Vanilla clears all forced chunks in the test dimension when a batch finishes.
        var level = info.getLevel();
        var currentlyForced = new LongArraySet(level.getForceLoadedChunks());
        for (long chunk : currentlyForced) {
            if (!previous.contains(chunk)) level.setChunkForced(ChunkPos.getX(chunk), ChunkPos.getZ(chunk), false);
        }
        for (long chunk : previous) {
            if (!currentlyForced.contains(chunk)) level.setChunkForced(ChunkPos.getX(chunk), ChunkPos.getZ(chunk), true);
        }
    }

    JsonElement status() {
        if (latest == null) return JsonNull.INSTANCE;
        var info = latest.info();
        var result = new JsonObject();
        result.addProperty("name", latest.name());
        result.addProperty("state", !info.isDone() ? "running" : info.hasSucceeded() ? "passed" : "failed");
        result.addProperty("tick", info.getTick());
        result.addProperty("dimension", info.getLevel().dimension().identifier().toString());
        result.add("origin", LabInspection.position(info.getTestOrigin()));
        if (info.getError() != null) result.addProperty("failure", LabEngine.message(info.getError()));
        result.addProperty("output_dir", latest.timeline().getParent().toString());
        return result;
    }

    JsonObject timeline(int offset, int limit) throws IOException {
        if (latest == null) throw new IllegalStateException("Run a scenario first");
        boolean live = !latest.info().isDone();
        var events = new JsonArray();
        boolean more;
        if (live) {
            List<JsonObject> recorded = recorder == null ? List.of() : recorder.events();
            int end = (int) Math.min(recorded.size(), (long) offset + limit);
            for (int i = offset; i < end; i++) events.add(recorded.get(i));
            more = end < recorded.size();
        } else {
            more = readTimeline(offset, limit, events);
        }
        var result = new JsonObject();
        result.addProperty("scenario", latest.name());
        result.addProperty("live", live);
        result.addProperty("offset", offset);
        if (more) result.addProperty("next_offset", offset + events.size());
        result.add("events", events);
        return result;
    }

    private boolean readTimeline(int offset, int limit, JsonArray events) throws IOException {
        Path path = latest.timeline();
        if (!Files.isRegularFile(path) || Files.getLastModifiedTime(path).equals(latest.previousTimeline())) {
            throw new IllegalStateException("The latest scenario did not produce a timeline");
        }
        try (var stream = Files.lines(path)) {
            var lines = stream.skip(offset).limit(limit + 1L).iterator();
            while (lines.hasNext() && events.size() < limit) {
                events.add(JsonParser.parseString(lines.next()));
            }
            return lines.hasNext();
        }
    }

    private record Run(String name, GameTestInfo info, LongSet previouslyForced, Path timeline,
                       FileTime previousTimeline, CompletableFuture<JsonObject> reply) {
    }
}
