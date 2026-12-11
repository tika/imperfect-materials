package me.swpie.impat.lab;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.Strictness;
import com.google.gson.stream.JsonReader;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.Identifier;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A scenario, read from {@code lab/scenarios/<name>.json} or built in code.
 *
 * @param optOuts        always-on rules and probes this scenario skips, each with its written reason
 * @param probeAt        the tick the derived probe runs act at, or null for the default
 * @param expectFailures for harness self-tests: rule name to a fragment its failure detail must contain
 * @param probe          set on a derived probe run, null on a scenario as written
 */
public record Scenario(String name, String description, int maxTicks, Map<String, Placement> blocks,
                List<Supply> inventory, List<Action> actions, List<Expectation> expectations,
                List<Transform> transforms, MachineReference machineReference,
                Map<String, String> optOuts, Integer probeAt, Map<String, String> expectFailures, Probe probe) {
    /** A scenario with no opt-outs, probe settings or expected failures. */
    public Scenario(String name, String description, int maxTicks, Map<String, Placement> blocks,
                    List<Supply> inventory, List<Action> actions, List<Expectation> expectations,
                    List<Transform> transforms, MachineReference machineReference) {
        this(name, description, maxTicks, blocks, inventory, actions, expectations, transforms, machineReference,
                Map.of(), null, Map.of(), null);
    }

    /** A derived run: which probe, against which scenario block, at which tick, settling for how many ticks after. */
    public record Probe(String kind, String target, int at, int settle) {}

    public Scenario withProbe(String runName, int maxTicks, List<Action> actions, List<Expectation> expectations,
                              MachineReference machineReference, Probe probe) {
        // A self-test lists a probe run's expected failures as "<probe>/<rule>".
        var expected = new LinkedHashMap<String, String>();
        expectFailures.forEach((key, fragment) -> {
            if (key.startsWith(probe.kind() + "/")) expected.put(key.substring(probe.kind().length() + 1), fragment);
        });
        return new Scenario(runName, description, maxTicks, blocks, inventory, actions, expectations, transforms,
                machineReference, optOuts, probeAt, Collections.unmodifiableMap(expected), probe);
    }

    public boolean optedOut(String rule) {
        return optOuts.containsKey(rule);
    }

    public record Placement(Identifier block, BlockPos pos, Map<String, String> properties, boolean place, List<String> itemFields) {}
    public record Supply(int slot, Identifier item, int count, Float purity) {}
    public record Condition(Identifier block, Map<String, String> properties) {}
    public record Action(String type, String target, int at, int slot, String label, Condition condition,
                  int timeout, String mark, BlockPos into, List<BlockPos> copyOffsets) {}
    public record Expectation(String name, String type, String target, Condition condition,
                       Identifier item, int count, Float purity, String mark, int tick, int tolerance,
                       JsonObject match) {}
    public record Transform(Map<Identifier, Integer> consume, Map<Identifier, Integer> produce) {}
    public record MachineReference(String target, String heading, List<String> blockProperties, Expectation collection,
                            Expectation completion, String startMark, Map<Identifier, String> consumedAs) {}

    static List<Scenario> discover() {
        return discover("lab/scenarios");
    }

    static List<Scenario> discover(String folder) {
        Path directory = Path.of(System.getProperty("lab.projectDir", ".")).resolve(folder);
        if (!Files.isDirectory(directory)) {
            if (System.getProperty("lab.projectDir") != null) {
                throw new IllegalStateException("Lab scenario directory is missing: " + directory);
            }
            return List.of();
        }
        try (var paths = Files.list(directory)) {
            return paths.filter(path -> path.getFileName().toString().endsWith(".json"))
                    .filter(Files::isRegularFile)
                    .sorted()
                    .map(Scenario::read)
                    .toList();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot list " + directory, e);
        }
    }

    private static Scenario read(Path path) {
        String filename = path.getFileName().toString();
        String name = filename.substring(0, filename.length() - ".json".length());
        try (var source = new JsonReader(Files.newBufferedReader(path))) {
            source.setStrictness(Strictness.STRICT);
            return parse(name, JsonParser.parseReader(source).getAsJsonObject(), path.toString());
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + path, e);
        } catch (RuntimeException e) {
            if (e instanceof InvalidScenario) throw e;
            throw new IllegalArgumentException("Invalid lab scenario " + path + ": " + e, e);
        }
    }

    /** Validates and builds a scenario from its JSON form, for scenarios built in code (the fuzzer). */
    public static Scenario fromJson(String name, JsonObject json) {
        return parse(name, json, name);
    }

    private static Scenario parse(String name, JsonObject json, String source) {
        try {
            require(name.matches("[a-z0-9_-]+"), "invalid scenario filename");
            var blocks = new LinkedHashMap<String, Placement>();
            var positions = new HashSet<BlockPos>();
            for (var entry : json.getAsJsonObject("blocks").entrySet()) {
                var placement = entry.getValue().getAsJsonObject();
                BlockPos pos = position(placement.get("pos"));
                require(positions.add(pos), "multiple blocks at " + pos.toShortString());
                List<String> itemFields = array(placement, "item_fields").stream().map(JsonElement::getAsString).toList();
                require(new HashSet<>(itemFields).size() == itemFields.size(), "duplicate item field on " + entry.getKey());
                blocks.put(entry.getKey(), new Placement(id(placement, "block"), pos, properties(placement),
                        placement.has("place") && placement.get("place").getAsBoolean(), itemFields));
            }
            require(!blocks.isEmpty(), "at least one block is required");
            var inventory = new ArrayList<Supply>();
            var slots = new HashSet<Integer>();
            for (var value : array(json, "inventory")) {
                var supply = value.getAsJsonObject();
                int slot = integer(supply, "slot", -1, 0, 40);
                require(slot >= 0 && slots.add(slot), "missing or duplicate inventory slot " + slot);
                inventory.add(new Supply(slot, id(supply, "item"),
                        integer(supply, "count", 1, 1, Integer.MAX_VALUE), purity(supply)));
            }
            int maxTicks = integer(json, "max_ticks", 400, 2, Integer.MAX_VALUE);
            var actions = new ArrayList<Action>();
            var marks = new HashSet<String>();
            int previousAt = 0;
            for (var value : array(json, "actions")) {
                var action = value.getAsJsonObject();
                String type = action.get("type").getAsString();
                String target = target(action, blocks);
                int at = integer(action, "at", -1, previousAt, maxTicks - 2);
                previousAt = Math.max(previousAt, at);
                String label = string(action, "label", type.replace('_', ' ') + " " + target);
                String mark = string(action, "mark", null);
                require(mark == null || marks.add(mark), "duplicate action mark " + mark);
                actions.add(switch (type) {
                    case "use", "sneak_use", "break" -> new Action(type, target, at,
                            integer(action, "slot", 8, 0, 8), label, null, 0, mark, null, List.of());
                    case "wait" -> new Action(type, target, at, 0, label, condition(action),
                            integer(action, "timeout", maxTicks - 1, 1, maxTicks - 1), mark, null, List.of());
                    case "save_reload" -> new Action(type, target, at, 0, label, null, 0, mark,
                            position(action.get("into")), array(action, "copy_offsets").stream()
                                    .map(Scenario::position).toList());
                    default -> throw new IllegalArgumentException("unknown action type " + type);
                });
            }
            var expectations = new ArrayList<Expectation>();
            var rules = new HashSet<>(Set.of("item_conservation", "save_reload_consistency", "scenario_execution"));
            for (var value : array(json, "expectations")) {
                var expectation = value.getAsJsonObject();
                String rule = expectation.get("name").getAsString();
                String type = expectation.get("type").getAsString();
                require(rules.add(rule), "duplicate or reserved expectation name " + rule);
                expectations.add(switch (type) {
                    case "inventory", "drops" -> new Expectation(rule, type, null, null,
                            id(expectation, "item"), integer(expectation, "count", 1, 0, Integer.MAX_VALUE),
                            purity(expectation), null, 0, 0, null);
                    case "block" -> new Expectation(rule, type, target(expectation, blocks), condition(expectation),
                            null, 0, null, null, 0, 0, null);
                    case "event" -> {
                        JsonObject match = expectation.getAsJsonObject("match");
                        require(match != null && !match.isEmpty(), "event expectation " + rule + " requires a match object");
                        yield new Expectation(rule, type, target(expectation, blocks), null, null,
                                integer(expectation, "count", 1, 0, Integer.MAX_VALUE), null, null, 0, 0, match);
                    }
                    case "tick" -> {
                        String mark = expectation.get("mark").getAsString();
                        require(marks.contains(mark), "unknown action mark " + mark);
                        yield new Expectation(rule, type, null, null, null, 0, null, mark,
                                integer(expectation, "tick", 0, 0, maxTicks - 1),
                                integer(expectation, "tolerance", 0, 0, maxTicks - 1), null);
                    }
                    default -> throw new IllegalArgumentException("unknown expectation type " + type);
                });
            }
            var transforms = new ArrayList<Transform>();
            for (var value : array(json, "transforms")) {
                var transform = value.getAsJsonObject();
                transforms.add(new Transform(counts(transform, "consume"), counts(transform, "produce")));
            }
            MachineReference reference = null;
            if (json.has("machine_reference")) {
                var report = json.getAsJsonObject("machine_reference");
                String startMark = report.get("start_mark").getAsString();
                require(marks.contains(startMark), "unknown action mark " + startMark);
                var consumedAs = new LinkedHashMap<Identifier, String>();
                if (report.has("consumed_as")) {
                    report.getAsJsonObject("consumed_as").entrySet().forEach(entry ->
                            consumedAs.put(Identifier.parse(entry.getKey()), entry.getValue().getAsString()));
                }
                reference = new MachineReference(target(report, blocks), report.get("heading").getAsString(),
                        array(report, "block_properties").stream().map(JsonElement::getAsString).toList(),
                        findExpectation(report, "collection", "inventory", expectations),
                        findExpectation(report, "completion", "tick", expectations), startMark, Map.copyOf(consumedAs));
            }
            Integer probeAt = json.has("probe_at") ? integer(json, "probe_at", 0, 1, maxTicks - 2) : null;
            return new Scenario(name, string(json, "description", ""), maxTicks,
                    Collections.unmodifiableMap(blocks), List.copyOf(inventory),
                    List.copyOf(actions), List.copyOf(expectations), List.copyOf(transforms), reference,
                    reasons(json, "rule_opt_outs"), probeAt, reasons(json, "expect_failures"), null);
        } catch (RuntimeException e) {
            throw new InvalidScenario("Invalid lab scenario " + source + ": " + e, e);
        }
    }

    private static final class InvalidScenario extends IllegalArgumentException {
        private InvalidScenario(String message, Throwable cause) {
            super(message, cause);
        }
    }

    private static Expectation findExpectation(JsonObject report, String field, String type, List<Expectation> expectations) {
        String name = report.get(field).getAsString();
        return expectations.stream().filter(rule -> rule.name().equals(name) && rule.type().equals(type)).findFirst()
                .orElseThrow(() -> new IllegalArgumentException(field + " must name an " + type + " expectation"));
    }

    private static String target(JsonObject json, Map<String, Placement> blocks) {
        String target = json.get("target").getAsString();
        require(blocks.containsKey(target), "unknown target " + target);
        return target;
    }

    private static Condition condition(JsonObject json) {
        Identifier block = json.has("block") ? id(json, "block") : null;
        var properties = properties(json);
        require(block != null || !properties.isEmpty(), "a block condition needs a block or properties");
        return new Condition(block, properties);
    }

    /** A map of names to non-blank text, such as an opt-out and its reason. */
    private static Map<String, String> reasons(JsonObject json, String key) {
        var reasons = new LinkedHashMap<String, String>();
        if (json.has(key)) {
            for (var entry : json.getAsJsonObject(key).entrySet()) {
                String text = entry.getValue().getAsString();
                require(!text.isBlank(), key + "." + entry.getKey() + " needs a written reason");
                reasons.put(entry.getKey(), text);
            }
        }
        return Collections.unmodifiableMap(reasons);
    }

    private static Map<String, String> properties(JsonObject json) {
        var properties = new LinkedHashMap<String, String>();
        if (json.has("properties")) {
            json.getAsJsonObject("properties").entrySet()
                    .forEach(entry -> properties.put(entry.getKey(), entry.getValue().getAsString()));
        }
        return Collections.unmodifiableMap(properties);
    }

    private static Map<Identifier, Integer> counts(JsonObject object, String key) {
        var counts = new LinkedHashMap<Identifier, Integer>();
        if (object.has(key)) {
            var json = object.getAsJsonObject(key);
            for (String item : json.keySet()) {
                int count = integer(json, item, 0, 1, Integer.MAX_VALUE);
                var id = Identifier.parse(item);
                require(counts.putIfAbsent(id, count) == null, "duplicate item " + id);
            }
        }
        return Collections.unmodifiableMap(counts);
    }

    private static List<JsonElement> array(JsonObject json, String name) {
        return json.has(name) ? json.getAsJsonArray(name).asList() : List.of();
    }

    private static Identifier id(JsonObject json, String name) {
        return Identifier.parse(json.get(name).getAsString());
    }

    private static int integer(JsonObject json, String name, int fallback, int min, int max) {
        if (!json.has(name)) return fallback;
        int number = json.get(name).getAsBigDecimal().intValueExact();
        require(number >= min && number <= max, name + " must be between " + min + " and " + max);
        return number;
    }

    private static Float purity(JsonObject json) {
        if (!json.has("purity")) return null;
        float value = json.get("purity").getAsFloat();
        require(value >= 0 && value <= 1, "purity must be between 0 and 1");
        return value;
    }

    private static String string(JsonObject json, String name, String fallback) {
        return json.has(name) ? json.get(name).getAsString() : fallback;
    }

    private static BlockPos position(JsonElement value) {
        var json = value.getAsJsonArray();
        require(json.size() == 3, "position must be [x, y, z]");
        return new BlockPos(json.get(0).getAsBigDecimal().intValueExact(),
                json.get(1).getAsBigDecimal().intValueExact(), json.get(2).getAsBigDecimal().intValueExact());
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new IllegalArgumentException(message);
    }
}
