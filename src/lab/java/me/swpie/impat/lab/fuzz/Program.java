package me.swpie.impat.lab.fuzz;

import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import me.swpie.impat.lab.fuzz.Kind.Cell;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * A generated scenario before it becomes JSON: what the generator draws and the shrinker cuts.
 * The derived parts of the JSON (item fields, transforms, reload copy offsets, wait conditions) come from {@link Model},
 * so every program that the model accepts serialises to a valid scenario.
 */
record Program(List<Block> blocks, List<Supply> inventory, List<Step> steps) {
    record Block(String name, Kind kind, Cell pos) {}

    record Supply(int slot, String item, int count) {}

    /** {@code type} is use, sneak_use, break, save_reload or wait. {@code into} is only set for save_reload. */
    record Step(String type, String target, int at, int slot, Cell into) {
        Step withAt(int newAt) {
            return new Step(type, target, newAt, slot, into);
        }
    }

    static String anvil(String hammer) {
        return hammer + "_anvil";
    }

    /** The program block a target name belongs to (a hammer's anvil belongs to its hammer). */
    Block owner(String target) {
        for (Block block : blocks) {
            if (block.name.equals(target) || block.kind == Kind.HAMMER && anvil(block.name).equals(target)) return block;
        }
        return null;
    }

    int itemCount() {
        return inventory.stream().mapToInt(Supply::count).sum();
    }

    int lastTick() {
        return steps.isEmpty() ? 0 : steps.getLast().at;
    }

    /** One number to compare programs: blocks + inventory stacks + actions. */
    int size() {
        return blocks.size() + inventory.size() + steps.size();
    }

    String describeSize() {
        return "%d blocks, %d stacks (%d items), %d actions, last action at tick %d".formatted(
                blocks.size(), inventory.size(), itemCount(), steps.size(), lastTick());
    }

    static int maxTicks(Program program) {
        return Math.max(20, program.lastTick() + 10);
    }

    /** The scenario JSON, in the same format as lab/scenarios/*.json. */
    JsonObject toJson(Model.Evaluation evaluation, String description, String comment) {
        var json = new JsonObject();
        json.addProperty("description", description);
        if (comment != null) json.addProperty("comment", comment);
        json.addProperty("max_ticks", maxTicks(this));
        var blocksJson = new JsonObject();
        for (Block block : blocks) {
            var placement = new JsonObject();
            placement.addProperty("block", block.kind.block);
            placement.add("pos", position(block.pos));
            if (block.kind == Kind.BLOOMERY || block.kind == Kind.HAMMER) placement.addProperty("place", true);
            if (!block.kind.itemFields.isEmpty()) {
                var fields = new JsonArray();
                block.kind.itemFields.forEach(fields::add);
                placement.add("item_fields", fields);
            }
            blocksJson.add(block.name, placement);
            if (block.kind == Kind.HAMMER) {
                var anvil = new JsonObject();
                anvil.addProperty("block", block.kind.block);
                anvil.add("pos", position(block.pos.plus(Cell.ANVIL)));
                var properties = new JsonObject();
                properties.addProperty("extension", "true");
                anvil.add("properties", properties);
                blocksJson.add(anvil(block.name), anvil);
            }
        }
        json.add("blocks", blocksJson);
        var inventoryJson = new JsonArray();
        for (Supply supply : inventory) {
            var entry = new JsonObject();
            entry.addProperty("slot", supply.slot);
            entry.addProperty("item", supply.item);
            entry.addProperty("count", supply.count);
            inventoryJson.add(entry);
        }
        json.add("inventory", inventoryJson);
        var actions = new JsonArray();
        for (int index = 0; index < steps.size(); index++) {
            Step step = steps.get(index);
            var action = new JsonObject();
            action.addProperty("at", step.at);
            action.addProperty("type", step.type);
            action.addProperty("target", step.target);
            switch (step.type) {
                case "save_reload" -> {
                    action.add("into", position(step.into));
                    List<Cell> offsets = evaluation.copyOffsets().get(index);
                    if (!offsets.isEmpty()) {
                        var array = new JsonArray();
                        offsets.forEach(offset -> array.add(position(offset)));
                        action.add("copy_offsets", array);
                    }
                }
                case "wait" -> {
                    Model.Condition condition = evaluation.waits().get(index);
                    if (condition.block() != null) action.addProperty("block", condition.block());
                    if (!condition.properties().isEmpty()) {
                        var properties = new JsonObject();
                        condition.properties().forEach(properties::addProperty);
                        action.add("properties", properties);
                    }
                    action.addProperty("timeout", 5);
                }
                default -> action.addProperty("slot", step.slot);
            }
            actions.add(action);
        }
        json.add("actions", actions);
        var transforms = new JsonArray();
        if (!evaluation.consumed().isEmpty() || !evaluation.produced().isEmpty()) {
            var transform = new JsonObject();
            if (!evaluation.consumed().isEmpty()) transform.add("consume", counts(evaluation.consumed()));
            if (!evaluation.produced().isEmpty()) transform.add("produce", counts(evaluation.produced()));
            transforms.add(transform);
        }
        json.add("transforms", transforms);
        return json;
    }

    /** A stable short hash of the scenario's content (without description or comment). */
    static String hash(JsonObject scenario) {
        var copy = scenario.deepCopy();
        copy.remove("description");
        copy.remove("comment");
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256").digest(copy.toString().getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest).substring(0, 8);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    static String pretty(JsonObject json) {
        String text = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create().toJson(json);
        // Keep positions on one line, as in the hand-written scenarios.
        return text.replaceAll("\\[\\s*(-?\\d+),\\s*(-?\\d+),\\s*(-?\\d+)\\s*]", "[$1, $2, $3]") + "\n";
    }

    private static JsonObject counts(Map<String, Integer> counts) {
        var json = new JsonObject();
        new TreeMap<>(counts).forEach(json::addProperty);
        return json;
    }

    private static JsonArray position(Cell cell) {
        var array = new JsonArray();
        array.add(cell.x());
        array.add(cell.y());
        array.add(cell.z());
        return array;
    }
}
