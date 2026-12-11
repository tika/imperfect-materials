package me.swpie.impat.lab;

import com.google.gson.JsonArray;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.mojang.serialization.JsonOps;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.storage.TagValueOutput;

import java.util.UUID;

final class LabInspection {
    private LabInspection() {
    }

    static ServerLevel level(MinecraftServer server, String dimension) {
        Identifier id = Identifier.tryParse(dimension);
        if (id == null) throw new IllegalArgumentException("Invalid dimension: " + dimension);
        ServerLevel level = server.getLevel(ResourceKey.create(Registries.DIMENSION, id));
        if (level == null) throw new IllegalArgumentException("Unknown dimension: " + dimension);
        return level;
    }

    static JsonObject block(ServerLevel level, BlockPos pos, boolean entityOnly) {
        if (!level.isInWorldBounds(pos)) throw new IllegalArgumentException("Position is outside the world bounds");
        var result = new JsonObject();
        result.addProperty("dimension", level.dimension().identifier().toString());
        result.add("pos", position(pos));
        result.addProperty("game_time", level.getGameTime());
        if (!entityOnly) {
            var state = level.getBlockState(pos);
            result.addProperty("block", BuiltInRegistries.BLOCK.getKey(state.getBlock()).toString());
            var properties = new JsonObject();
            for (var property : state.getProperties()) {
                properties.addProperty(property.getName(), propertyValue(state, property));
            }
            result.add("properties", properties);
        }
        var entity = level.getBlockEntity(pos);
        result.add("block_entity", entity == null ? JsonNull.INSTANCE : NbtOps.INSTANCE.convertTo(JsonOps.INSTANCE,
                entity.saveWithFullMetadata(level.registryAccess())));
        return result;
    }

    private static <T extends Comparable<T>> String propertyValue(BlockState state, Property<T> property) {
        return property.getName(state.getValue(property));
    }

    static JsonObject entity(ServerLevel level, String key) {
        var entity = key.matches("[0-9]+")
                ? level.getEntity(Integer.parseInt(key)) : level.getEntity(UUID.fromString(key));
        if (entity == null) throw new IllegalArgumentException("No loaded entity with UUID or id " + key);
        var result = new JsonObject();
        result.addProperty("dimension", level.dimension().identifier().toString());
        result.addProperty("game_time", level.getGameTime());
        result.addProperty("type", BuiltInRegistries.ENTITY_TYPE.getKey(entity.getType()).toString());
        result.addProperty("id", entity.getId());
        result.addProperty("uuid", entity.getStringUUID());
        try (var problems = new ProblemReporter.ScopedCollector(entity.problemPath(), LabEngine.LOGGER)) {
            var output = TagValueOutput.createWithContext(problems, level.registryAccess());
            entity.saveWithoutId(output);
            result.add("nbt", NbtOps.INSTANCE.convertTo(JsonOps.INSTANCE, output.buildResult()));
        }
        return result;
    }

    static JsonArray position(BlockPos pos) {
        var array = new JsonArray();
        array.add(pos.getX());
        array.add(pos.getY());
        array.add(pos.getZ());
        return array;
    }
}
