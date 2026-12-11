package me.swpie.impat.lab;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.foundation.ModDataComponents;
import me.swpie.impat.foundation.utils.MaterialGrade;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.Container;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.UUID;
import java.util.function.Consumer;

public final class ScenarioRunner {
    private final Scenario scenario;
    private final GameTestHelper helper;
    private final ServerLevel level;
    private final LabRecorder recorder;
    private final BlockPos origin;
    private final Map<BlockPos, String> tracked = new LinkedHashMap<>();
    private final Map<BlockPos, List<String>> itemFields = new HashMap<>();
    private final Map<String, Integer> marks = new LinkedHashMap<>();
    private final List<Replay> replays = new ArrayList<>();
    private final List<ServerPlayer> players = new ArrayList<>();
    private final Set<UUID> replayDrops = new HashSet<>();
    private final Set<UUID> primaryDrops = new HashSet<>();
    private final Map<BlockPos, DetachedSnapshot> lastSaved = new HashMap<>();
    private final Set<BlockPos> checkedPositions = new HashSet<>();
    private final Map<Identifier, Long> initial = new TreeMap<>();
    private ServerPlayer player;
    private int nextAction;
    private int waitStart = -1;
    private int checkedSaves;
    private String detachedFailure;
    private boolean finished;
    private Consumer<List<RuleResult>> resultListener;

    private ScenarioRunner(Scenario scenario, GameTestHelper helper) {
        this.scenario = scenario;
        this.helper = helper;
        level = helper.getLevel();
        origin = helper.absolutePos(BlockPos.ZERO);
        recorder = new LabRecorder(level, origin, helper.getBounds());
    }

    static void run(Scenario scenario, GameTestHelper helper) {
        var runner = new ScenarioRunner(scenario, helper);
        runner.execute(runner::start);
    }

    // ---- Entry point for scenarios built in code (the fuzzer in me.swpie.impat.lab.fuzz) ----

    /** One rule's outcome, as reported to {@link #run(Scenario, GameTestHelper, Consumer)}. */
    public record RuleResult(String name, boolean passed, String detail) {}

    /**
     * Runs a scenario built in code. {@code results} receives the rule results exactly once, when the run ends:
     * the expectations and the always-on rules, or a single failed {@code scenario_execution} if the run crashed.
     */
    public static void run(Scenario scenario, GameTestHelper helper, Consumer<List<RuleResult>> results) {
        var runner = new ScenarioRunner(scenario, helper);
        runner.resultListener = results;
        runner.execute(runner::start);
    }

    private void report(List<Rule> rules) {
        if (resultListener == null) return;
        Consumer<List<RuleResult>> listener = resultListener;
        resultListener = null;
        listener.accept(rules.stream().map(rule -> new RuleResult(rule.name(), rule.passed(), rule.detail())).toList());
    }

    // ---- End of the entry point ----

    private void start() {
        recorder.start();
        LabEngine.recording(scenario.name(), recorder);
        player = labPlayer("main");
        scenario.blocks().forEach((name, placement) -> {
            checkBounds(placement.pos());
            BlockPos pos = absolute(placement.pos());
            tracked.put(pos, name);
            if (!placement.itemFields().isEmpty()) itemFields.put(pos, placement.itemFields());
            BlockState state = lookup(BuiltInRegistries.BLOCK, placement.block()).defaultBlockState();
            for (var property : placement.properties().entrySet()) {
                var definition = state.getBlock().getStateDefinition().getProperty(property.getKey());
                if (definition == null) throw new IllegalArgumentException("Unknown property " + property + " on " + placement.block());
                state = setProperty(state, definition, property.getValue());
            }
            helper.setBlock(placement.pos(), state);
            if (placement.place()) state.getBlock().setPlacedBy(level, pos, state,
                    player, new ItemStack(state.getBlock().asItem()));
        });
        for (Scenario.Supply supply : scenario.inventory()) {
            ItemStack stack = new ItemStack(lookup(BuiltInRegistries.ITEM, supply.item()), supply.count());
            if (stack.isEmpty() || stack.getCount() > stack.getMaxStackSize()) {
                throw new IllegalArgumentException("Invalid stack of " + supply.count() + " × " + supply.item());
            }
            if (supply.purity() != null) stack.set(ModDataComponents.PURITY.get(), supply.purity());
            player.getInventory().setItem(supply.slot(), stack);
        }
        for (Scenario.Expectation expectation : scenario.expectations()) {
            if (expectation.item() != null) lookup(BuiltInRegistries.ITEM, expectation.item());
        }
        for (Scenario.Transform transform : scenario.transforms()) {
            transform.consume().keySet().forEach(id -> lookup(BuiltInRegistries.ITEM, id));
            transform.produce().keySet().forEach(id -> lookup(BuiltInRegistries.ITEM, id));
        }
        identifyDrops();
        checkDetachedReloads();
        initial.putAll(counts(primaryItems()));
        helper.onEachTick(() -> execute(this::tick));
    }

    private void tick() {
        int now = recorder.now();
        while (nextAction < scenario.actions().size()) {
            Scenario.Action action = scenario.actions().get(nextAction);
            if (action.at() > now) break;
            if (action.at() >= 0 && action.at() < now && waitStart < 0) {
                throw new IllegalStateException("Missed tick " + action.at() + " for action \"" + action.label() + "\"");
            }
            switch (action.type()) {
                case "wait" -> {
                    if (waitStart < 0) waitStart = now;
                    if (!matches(level.getBlockState(absolute(relative(action.target()))), action.condition())) {
                        if (now - waitStart >= action.timeout()) {
                            throw new IllegalStateException("Timed out at tick " + now + " waiting for " + action.target()
                                    + " to match " + describe(action.condition()));
                        }
                    } else {
                        // Record the state that satisfied the wait before a later action can change it.
                        recorder.snapshot();
                        waitStart = -1;
                    }
                }
                case "save_reload" -> saveReload(action, now);
                default -> interact(action);
            }
            if (waitStart >= 0) break;
            checkDetachedReloads();
            if (action.mark() != null) marks.put(action.mark(), now);
            nextAction++;
        }
        identifyDrops();
        checkDetachedReloads();
        recorder.snapshot();
        for (Replay replay : replays) compareState(replay, now);
        if (nextAction == scenario.actions().size()) {
            finish();
        } else if (now >= scenario.maxTicks() - 2) {
            throw new IllegalStateException("Scenario reached its tick limit at action " + (nextAction + 1)
                    + ": " + scenario.actions().get(nextAction).label());
        }
    }

    private void interact(Scenario.Action action) {
        List<Replay> mirrors = replays.stream().filter(replay -> replay.targets.containsKey(action.target())).toList();
        for (Replay replay : mirrors) {
            // Copy the stacks: Inventory.replaceWith shares them, so the mirror would spend the main player's items.
            for (int slot = 0; slot < player.getInventory().getContainerSize(); slot++) {
                replay.player.getInventory().setItem(slot, player.getInventory().getItem(slot).copy());
            }
        }
        List<ItemStack> dropped = interact(action, player, action.target(), relative(action.target()), primaryDrops);
        for (Replay replay : mirrors) {
            Target copy = replay.targets.get(action.target());
            List<ItemStack> mirrorDrops = interact(action, replay.player, copy.name(), copy.pos(), replayDrops);
            if (!sameInventory(player, replay.player) || !stackTotals(dropped).equals(stackTotals(mirrorDrops))) {
                replay.fail("different inventory or drops after action \"" + action.label() + "\" at tick " + recorder.now());
            }
        }
    }

    private List<ItemStack> interact(Scenario.Action action, ServerPlayer user, String name, BlockPos pos,
                                     Set<UUID> destination) {
        Set<UUID> before = new HashSet<>();
        for (ItemEntity entity : helper.getEntities(EntityTypes.ITEM)) before.add(entity.getUUID());
        recorder.action(action.label(), absolute(pos));
        user.getInventory().setSelectedSlot(action.slot());
        user.setShiftKeyDown(action.type().equals("sneak_use"));
        try {
            if (action.type().equals("break")) {
                BlockPos absolute = absolute(pos);
                BlockState beforeBreak = level.getBlockState(absolute);
                if (beforeBreak.isAir() || !user.gameMode.destroyBlock(absolute)
                        || level.getBlockState(absolute).is(beforeBreak.getBlock())) {
                    throw new IllegalStateException("Could not break " + name);
                }
            } else {
                helper.useBlock(pos, user);
            }
        } finally {
            user.setShiftKeyDown(false);
            recorder.endAction();
        }
        var spawned = new ArrayList<ItemStack>();
        for (ItemEntity entity : helper.getEntities(EntityTypes.ITEM)) {
            if (before.contains(entity.getUUID())) continue;
            destination.add(entity.getUUID());
            if (destination == replayDrops) entity.setNeverPickUp();
            spawned.add(entity.getItem().copy());
        }
        return spawned;
    }

    private void saveReload(Scenario.Action action, int now) {
        String name = action.target() + "_reload";
        for (int index = 2; trackedName(name); index++) name = action.target() + "_reload_" + index;
        BlockPos source = relative(action.target());
        recorder.action(action.label(), absolute(source));
        recorder.endAction();
        if (level.getBlockEntity(absolute(source)) == null) {
            throw new IllegalStateException("save_reload requires a block entity at " + action.target());
        }
        var copies = new LinkedHashMap<BlockPos, BlockPos>();
        copies.put(source, action.into());
        for (BlockPos offset : action.copyOffsets()) {
            copies.put(source.offset(offset), action.into().offset(offset));
        }
        for (var copy : copies.entrySet()) {
            checkBounds(copy.getKey());
            BlockPos destination = copy.getValue();
            checkBounds(destination);
            if (copies.containsKey(destination) || tracked.containsKey(absolute(destination))
                    || replays.stream().anyMatch(replay -> replay.copies.containsValue(destination))
                    || !level.getBlockState(absolute(destination)).isAir()) {
                throw new IllegalArgumentException("Reload destination is occupied: " + destination.toShortString());
            }
        }
        var replay = new Replay(name, now, copies, labPlayer(name));
        replays.add(replay);
        for (var entry : copies.entrySet()) {
            level.setBlock(absolute(entry.getValue()), level.getBlockState(absolute(entry.getKey())), Block.UPDATE_ALL);
        }
        for (var entry : copies.entrySet()) {
            BlockPos from = absolute(entry.getKey());
            BlockPos to = absolute(entry.getValue());
            BlockEntity original = level.getBlockEntity(from);
            if (original != null) {
                BlockEntity fresh = level.getBlockEntity(to);
                if (fresh == null || fresh.getType() != original.getType()) {
                    throw new IllegalStateException("Reload destination did not create the expected block entity at " + to);
                }
                CompoundTag saved = original.saveWithoutMetadata(level.registryAccess());
                fresh.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved.copy()));
                if (!saved.equals(fresh.saveWithoutMetadata(level.registryAccess()))) {
                    replay.fail("saved data changed while loading " + entry.getKey().toShortString());
                }
            }
        }
        for (var entry : scenario.blocks().entrySet()) {
            BlockPos destination = copies.get(entry.getValue().pos());
            if (destination != null) {
                String track = entry.getKey().equals(action.target()) ? name : name + "/" + entry.getKey();
                replay.targets.put(entry.getKey(), new Target(track, destination));
                tracked.put(absolute(destination), track);
            }
        }
        // Exclude the asymmetric creation events, but compare any other actions on this same tick.
        recorder.snapshot();
        replay.eventStart = recorder.events().size();
    }

    private boolean trackedName(String name) {
        return scenario.blocks().containsKey(name) || replays.stream().anyMatch(replay -> replay.name.equals(name));
    }

    private void compareState(Replay replay, int now) {
        for (var pair : replay.copies.entrySet()) {
            BlockPos from = absolute(pair.getKey());
            BlockPos to = absolute(pair.getValue());
            if (!level.getBlockState(from).equals(level.getBlockState(to)) || !Objects.equals(savedAt(from), savedAt(to))) {
                replay.fail("state differs at tick " + now + " (source " + pair.getKey().toShortString() + ")");
            }
        }
    }

    private CompoundTag savedAt(BlockPos pos) {
        BlockEntity entity = level.getBlockEntity(pos);
        return entity == null ? null : entity.saveWithoutMetadata(level.registryAccess());
    }

    /** Uses an unattached instance, as when a chunk loads its saved entities. */
    private void checkDetachedReloads() {
        helper.forEveryBlockInStructure(relative -> {
            BlockPos pos = absolute(relative);
            BlockState state = level.getBlockState(pos);
            BlockEntity entity = state.hasBlockEntity() ? level.getBlockEntity(pos) : null;
            if (entity == null) {
                lastSaved.remove(pos);
                return;
            }
            var snapshot = new DetachedSnapshot(entity.getType(), state, entity.saveWithoutMetadata(level.registryAccess()));
            if (snapshot.equals(lastSaved.put(pos, snapshot))) return;
            checkedSaves++;
            checkedPositions.add(pos);
            try {
                BlockEntity fresh = snapshot.type().create(pos, state);
                if (fresh == null) {
                    failDetached(relative, "could not create a fresh instance");
                    return;
                }
                fresh.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(),
                        snapshot.data().copy()));
                if (!snapshot.data().equals(fresh.saveWithoutMetadata(level.registryAccess()))) {
                    failDetached(relative, "saved data changed");
                }
            } catch (RuntimeException failure) {
                failDetached(relative, failure.toString());
            }
        });
    }

    private void failDetached(BlockPos relative, String message) {
        if (detachedFailure == null) {
            detachedFailure = "detached reload at " + relative.toShortString() + " on tick " + recorder.now() + ": " + message;
        }
    }

    private List<ItemStack> primaryItems() {
        var result = new ArrayList<>(inventoryOf(player));
        result.addAll(drops());
        helper.forEveryBlockInStructure(relative -> {
            BlockPos pos = absolute(relative);
            if (replays.stream().anyMatch(replay -> replay.copies.containsValue(relative))) return;
            BlockEntity entity = level.getBlockEntity(pos);
            if (entity instanceof Container container) {
                for (int slot = 0; slot < container.getContainerSize(); slot++) result.add(container.getItem(slot));
            } else if (entity != null && itemFields.containsKey(pos)) {
                // Observe custom machine inventories through their declared saved stack fields.
                var data = TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), savedAt(pos));
                for (String key : itemFields.get(pos)) {
                    data.read(key, ItemStack.OPTIONAL_CODEC).ifPresent(result::add);
                }
            }
        });
        return result;
    }

    private List<ItemStack> drops() {
        return helper.getEntities(EntityTypes.ITEM).stream()
                .filter(entity -> !replayDrops.contains(entity.getUUID())).map(ItemEntity::getItem).toList();
    }

    private void identifyDrops() {
        for (ItemEntity entity : helper.getEntities(EntityTypes.ITEM)) {
            UUID id = entity.getUUID();
            if (primaryDrops.contains(id) || replayDrops.contains(id)) continue;
            if (replays.isEmpty() || nearPrimary(entity)) {
                primaryDrops.add(id);
            } else {
                replayDrops.add(id);
                entity.setNeverPickUp();
            }
        }
    }

    private boolean nearPrimary(ItemEntity entity) {
        // Drops emitted outside a driver action are assigned to the nearest fixture.
        double sourceDistance = Double.POSITIVE_INFINITY;
        double replayDistance = Double.POSITIVE_INFINITY;
        for (Scenario.Placement block : scenario.blocks().values()) {
            sourceDistance = Math.min(sourceDistance, entity.distanceToSqr(Vec3.atCenterOf(absolute(block.pos()))));
        }
        for (Replay replay : replays) {
            for (BlockPos pos : replay.copies.values()) {
                replayDistance = Math.min(replayDistance, entity.distanceToSqr(Vec3.atCenterOf(absolute(pos))));
            }
        }
        return sourceDistance <= replayDistance;
    }

    private void finish() {
        var rules = new ArrayList<Rule>();
        for (Scenario.Expectation expectation : scenario.expectations()) rules.add(evaluate(expectation));
        Balance balance = balance();
        rules.add(conservation(balance));
        rules.add(reloadConsistency());
        finished = true;
        cleanup();
        String summary = write(rules, balance);
        report(rules);
        List<String> failed = rules.stream().filter(rule -> !rule.passed()).map(Rule::toString).toList();
        if (!failed.isEmpty()) helper.fail("Lab rules failed: " + String.join("; ", failed));
        String mismatch = Reference.check(scenario.name(), summary);
        if (mismatch != null) {
            ImperfectMaterials.LOGGER.error("[lab] {}", mismatch);
            helper.fail("Lab summary does not match lab/references/" + scenario.name() + ".md (diff in the log)");
        }
        helper.succeed();
    }

    private Rule evaluate(Scenario.Expectation expected) {
        return switch (expected.type()) {
            case "block" -> {
                BlockState state = level.getBlockState(absolute(relative(expected.target())));
                yield new Rule(expected.name(), matches(state, expected.condition()),
                        expected.target() + ": expected " + describe(expected.condition()) + ", got " + state);
            }
            case "tick" -> {
                Integer actual = marks.get(expected.mark());
                yield new Rule(expected.name(), actual != null && Math.abs(actual - expected.tick()) <= expected.tolerance(),
                        "%s at tick %s, expected %d ± %d".formatted(expected.mark(), actual, expected.tick(), expected.tolerance()));
            }
            case "event" -> {
                long actual = recorder.events().stream().filter(event -> expected.target().equals(machine(event)))
                        .filter(event -> expected.match().entrySet().stream()
                                .allMatch(entry -> Objects.equals(entry.getValue(), event.get(entry.getKey()))))
                        .count();
                yield new Rule(expected.name(), actual == expected.count(),
                        "%s: expected %d × %s, got %d".formatted(expected.target(), expected.count(), expected.match(), actual));
            }
            default -> {
                var items = expected.type().equals("inventory") ? inventoryOf(player) : drops();
                long count = items.stream().filter(stack -> !stack.isEmpty() && itemId(stack).equals(expected.item()))
                        .filter(stack -> expected.purity() == null || expected.purity().equals(stack.get(ModDataComponents.PURITY.get())))
                        .mapToLong(ItemStack::getCount).sum();
                String purity = expected.purity() == null ? "" : ", purity " + expected.purity();
                yield new Rule(expected.name(), count == expected.count(),
                        "%s: expected %d × %s%s, got %d".formatted(expected.type(), expected.count(), expected.item(), purity, count));
            }
        };
    }

    private Balance balance() {
        Map<Identifier, Long> expected = new TreeMap<>(initial);
        Map<Identifier, Long> consumed = new LinkedHashMap<>();
        Map<Identifier, Long> produced = new LinkedHashMap<>();
        for (Scenario.Transform transform : scenario.transforms()) {
            transform.consume().forEach((item, count) -> {
                add(consumed, item, count);
                add(expected, item, -count);
            });
            transform.produce().forEach((item, count) -> {
                add(produced, item, count);
                add(expected, item, count);
            });
        }
        return new Balance(consumed, produced, expected, counts(primaryItems()));
    }

    private Rule conservation(Balance balance) {
        return new Rule("item_conservation", balance.expected().equals(balance.actual()),
                "initial: %s; consume: %s; produce: %s; expected: %s; found: %s".formatted(
                        describeCounts(initial), describeCounts(balance.consumed()), describeCounts(balance.produced()),
                        describeCounts(balance.expected()), describeCounts(balance.actual())));
    }

    private Rule reloadConsistency() {
        var results = new ArrayList<String>();
        boolean passed = detachedFailure == null;
        if (detachedFailure != null) {
            results.add(detachedFailure);
        } else if (checkedSaves == 0) {
            results.add("no block entities observed");
        } else {
            results.add("%d detached %s across %d %s: saved data reloads unchanged".formatted(
                    checkedSaves, checkedSaves == 1 ? "save" : "saves",
                    checkedPositions.size(), checkedPositions.size() == 1 ? "position" : "positions"));
        }
        for (Replay replay : replays) {
            int compared = 0;
            for (var target : replay.targets.entrySet()) {
                List<JsonObject> original = after(replay.eventStart, target.getKey(), absolute(relative(target.getKey())));
                List<JsonObject> reloaded = after(replay.eventStart, target.getValue().name(), absolute(target.getValue().pos()));
                compared += original.size();
                if (!original.equals(reloaded)) {
                    int index = 0;
                    while (index < Math.min(original.size(), reloaded.size())
                            && original.get(index).equals(reloaded.get(index))) index++;
                    replay.fail("timeline differs for " + target.getKey() + " at event " + (index + 1) + ": "
                            + (index < original.size() ? original.get(index) : "(missing)") + " vs "
                            + (index < reloaded.size() ? reloaded.get(index) : "(missing)"));
                }
            }
            replay.compared = compared;
            passed &= replay.failure == null;
            results.add("%s at tick %d: %s".formatted(replay.name, replay.tick, replay.failure == null
                    ? "saved data reloads unchanged; " + compared + " subsequent events match; replay results match"
                    : replay.failure));
        }
        return new Rule("save_reload_consistency", passed, String.join("; ", results));
    }

    private List<JsonObject> after(int index, String target, BlockPos base) {
        return recorder.events().stream().skip(index)
                // Packet delivery depends on each player's view. Compare the world's snapshots instead.
                .filter(event -> !type(event).equals(LabRecorder.BLOCK_UPDATE))
                .filter(event -> target.equals(machine(event)))
                .map(event -> {
                    JsonObject copy = event.deepCopy();
                    copy.remove("player");
                    // Sound pitch can be randomized between identical actions.
                    copy.remove("pitch");
                    if (copy.has("pos")) copy.add("pos", relativePosition(event, base));
                    return copy;
                }).toList();
    }

    private void execute(Runnable task) {
        if (finished) return;
        try {
            task.run();
        } catch (RuntimeException failure) {
            if (finished) throw failure; // finish already wrote the report and released resources
            finished = true;
            cleanup();
            var crash = new Rule("scenario_execution", false, failure.getMessage());
            write(List.of(crash), null);
            report(List.of(crash));
            throw failure;
        }
    }

    private void cleanup() {
        recorder.close();
        for (ServerPlayer user : players) level.getServer().getPlayerList().remove(user);
    }

    private String write(List<Rule> rules, Balance balance) {
        StringBuilder out = new StringBuilder("# Lab run: ").append(scenario.name()).append("\n\n");
        if (!scenario.description().isEmpty()) out.append(scenario.description()).append("\n\n");
        if (scenario.machineReference() != null && balance != null) {
            writeMachineReference(out, rules, balance, scenario.machineReference());
        } else {
            writeSummary(out, rules);
        }
        var directory = Reference.runDir(scenario.name());
        recorder.write(directory.resolve("timeline.jsonl"));
        String summary = out.toString();
        Reference.write(directory.resolve("summary.md"), summary);
        return summary;
    }

    private void writeSummary(StringBuilder out, List<Rule> rules) {
        out.append("## Key moments\n\n| Tick | Target | Event |\n|---:|---|---|\n");
        for (JsonObject event : recorder.events()) {
            String target = machine(event);
            if (target == null || !scenario.blocks().containsKey(target) || type(event).equals("block_entity")) continue;
            JsonObject display = event.deepCopy();
            display.add("pos", relativePosition(event, absolute(relative(target))));
            out.append("| ").append(event.get("tick").getAsInt()).append(" | ").append(cell(target))
                    .append(" | ").append(cell(describe(display))).append(" |\n");
        }
        out.append("\n## Final outputs\n\n");
        if (player != null) {
            out.append("- Inventory: ").append(describeStacks(inventoryOf(player))).append("\n");
            out.append("- Loose items: ").append(describeStacks(drops())).append("\n");
        }
        for (var mark : marks.entrySet()) out.append("- ").append(mark.getKey()).append(": tick ").append(mark.getValue()).append("\n");
        List<JsonObject> events = recorder.events();
        long trackedCount = events.stream().filter(event -> machine(event) != null).count();
        out.append("- Timeline: ").append(trackedCount).append(" named target events; ")
                .append(events.size()).append(" raw events, schema v").append(LabRecorder.SCHEMA_VERSION).append("\n");
        out.append("\n## Rules\n\n");
        rules.forEach(rule -> out.append("- ").append(rule).append("\n"));
    }

    /** Projects raw events into the original single-machine report, for an existing v1 reference. */
    private void writeMachineReference(StringBuilder out, List<Rule> rules, Balance balance, Scenario.MachineReference report) {
        out.append("## ").append(report.heading()).append("\n\n| Tick | Event |\n|---:|---|\n");
        Set<String> monitored = new HashSet<>(Set.of(report.target()));
        for (Replay replay : replays) {
            Target copy = replay.targets.get(report.target());
            if (copy != null) monitored.add(copy.name());
        }
        Map<String, List<String>> lastState = new HashMap<>();
        int projectedCount = 0;
        BlockPos base = absolute(relative(report.target()));
        for (JsonObject event : recorder.events()) {
            String target = machine(event);
            if (target == null || !monitored.contains(target)) continue;
            String eventType = type(event);
            String detail;
            switch (eventType) {
                case "block_state" -> {
                    var properties = event.getAsJsonObject("properties");
                    var state = report.blockProperties().stream().map(key ->
                            key + "=" + (properties.has(key) ? properties.get(key).getAsString() : "null")).toList();
                    if (state.equals(lastState.put(target, state))) continue;
                    detail = "Block state: " + String.join(", ", state);
                }
                case "sound", "particles" -> {
                    JsonObject local = event.deepCopy();
                    JsonArray position = relativePosition(event, base);
                    if (eventType.equals("sound")) {
                        // The v1 report located sounds at their containing block.
                        for (int axis = 0; axis < 3; axis++) position.set(axis, new JsonPrimitive(
                                Math.floor(position.get(axis).getAsDouble())));
                    }
                    local.add("pos", position);
                    detail = describe(local);
                }
                case "action", "overlay" -> detail = describe(event);
                case "block_entity" -> detail = null;
                default -> {
                    continue;
                }
            }
            projectedCount++;
            if (detail != null && target.equals(report.target())) {
                out.append("| ").append(event.get("tick").getAsInt()).append(" | ").append(cell(detail)).append(" |\n");
            }
        }
        Scenario.Expectation collection = report.collection();
        Scenario.Expectation completion = report.completion();
        List<ItemStack> collected = inventoryOf(player).stream()
                .filter(stack -> !stack.isEmpty() && itemId(stack).equals(collection.item())).toList();
        String result = collected.size() == 1 && collected.getFirst().getCount() == 1
                ? describeStack(collected.getFirst()) : describeStacks(collected);
        out.append("\n## Final outputs\n\n- Collected: ").append(result).append("\n");
        out.append("- Ready at tick ").append(marks.get(completion.mark())).append(" (fired at ")
                .append(marks.get(report.startMark())).append(", expected ").append(completion.tick()).append(" ± ")
                .append(completion.tolerance()).append(")\n");
        out.append("- Timeline: ").append(projectedCount).append(" events, schema v1\n");
        out.append("\n## Rules\n\n");
        for (Rule rule : rules) {
            Rule presented = switch (rule.name()) {
                case "item_conservation" -> machineBalance(rule, balance, report);
                case "save_reload_consistency" -> machineReplay(rule);
                default -> rule.name().equals(collection.name()) ? machineCollection(rule, collection, result) : rule;
            };
            out.append("- ").append(presented).append("\n");
        }
    }

    private static Rule machineCollection(Rule rule, Scenario.Expectation collection, String result) {
        String item = collection.item().getPath().replace('_', ' ');
        String quantity = collection.count() == 1 ? "a " : collection.count() + " × ";
        String purity = collection.purity() == null ? "" : " at purity " + collection.purity();
        return new Rule(rule.name(), rule.passed(), "expected " + quantity + item + purity + ", got " + result);
    }

    private Rule machineBalance(Rule rule, Balance balance, Scenario.MachineReference report) {
        // List inputs in declaration order, followed by unrelated inventory.
        var inputOrder = new LinkedHashMap<Identifier, Long>();
        for (Identifier item : balance.consumed().keySet()) {
            if (initial.containsKey(item)) inputOrder.put(item, initial.get(item));
        }
        inputOrder.putAll(initial);
        String inputs = String.join(" + ", inputOrder.entrySet().stream()
                .map(entry -> entry.getValue() + " " + entry.getKey().getPath()).toList());
        String consumed = String.join(" + ", balance.consumed().entrySet().stream()
                .map(entry -> entry.getValue() + " " + report.consumedAs().getOrDefault(entry.getKey(), entry.getKey().getPath())).toList());
        String produced = String.join(" + ", balance.produced().entrySet().stream()
                .map(entry -> entry.getValue() + " " + entry.getKey().getPath()).toList());
        String leftover = String.join(", ", balance.consumed().keySet().stream()
                .map(item -> balance.actual().getOrDefault(item, 0L) + " " + item.getPath()).toList());
        String output = String.join(", ", balance.produced().keySet().stream()
                .map(item -> balance.actual().getOrDefault(item, 0L) + " " + item.getPath()).toList());
        return new Rule("no_duplication", rule.passed(),
                "in: %s; declared: %s -> %s; left over: %s; out: %s".formatted(inputs, consumed, produced, leftover, output));
    }

    private Rule machineReplay(Rule rule) {
        if (replays.isEmpty() || detachedFailure != null) {
            return new Rule("save_reload_equivalence", rule.passed(), rule.detail());
        }
        return new Rule("save_reload_equivalence", rule.passed(), String.join("; ", replays.stream()
                .map(replay -> "saved at tick " + replay.tick + "; " + (replay.failure == null
                        ? "saved data reloads unchanged; " + replay.compared + " events after the save match; result matches"
                        : replay.failure)).toList()));
    }

    private static String cell(String text) {
        return text.replace("|", "\\|").replace("\n", " ");
    }

    private String machine(JsonObject event) {
        if (!event.has("pos")) return null;
        JsonArray pos = event.getAsJsonArray("pos");
        BlockPos at = BlockPos.containing(pos.get(0).getAsDouble() + origin.getX(),
                pos.get(1).getAsDouble() + origin.getY(), pos.get(2).getAsDouble() + origin.getZ());
        String exact = tracked.get(at);
        if (exact != null || !type(event).equals("particles")) return exact;
        // Effects can be emitted from the top of a multiblock rather than its controller.
        String nearest = null;
        int closestY = Integer.MIN_VALUE;
        for (var entry : tracked.entrySet()) {
            BlockPos base = entry.getKey();
            if (base.getX() == at.getX() && base.getZ() == at.getZ() && at.getY() >= base.getY() && base.getY() > closestY) {
                nearest = entry.getValue();
                closestY = base.getY();
            }
        }
        return nearest;
    }

    private JsonArray relativePosition(JsonObject event, BlockPos base) {
        JsonArray pos = event.getAsJsonArray("pos");
        JsonArray result = new JsonArray();
        result.add(LabRecorder.round(pos.get(0).getAsDouble() + origin.getX() - base.getX()));
        result.add(LabRecorder.round(pos.get(1).getAsDouble() + origin.getY() - base.getY()));
        result.add(LabRecorder.round(pos.get(2).getAsDouble() + origin.getZ() - base.getZ()));
        return result;
    }

    private static String type(JsonObject event) {
        return event.get("type").getAsString();
    }

    private static String describe(JsonObject event) {
        return switch (type(event)) {
            case "action" -> "Player: " + event.get("action").getAsString();
            case "block_state" -> "Block state: `" + event.get("block").getAsString() + "` " + event.get("properties");
            case "sound" -> "Sound `" + event.get("sound").getAsString() + "` at " + event.get("pos");
            case "particles" -> "Particles `" + event.get("particle").getAsString() + "` ×" + event.get("count") + " at " + event.get("pos");
            case "overlay" -> "Overlay " + (event.get("key").isJsonNull() ? "" : "`" + event.get("key").getAsString() + "`: ")
                    + "\"" + event.get("text").getAsString() + "\"";
            default -> event.toString();
        };
    }

    private static String describe(Scenario.Condition condition) {
        return (condition.block() == null ? "" : condition.block() + " ") + condition.properties();
    }

    private static String describeStacks(List<ItemStack> stacks) {
        List<String> items = stacks.stream().filter(stack -> !stack.isEmpty())
                .map(stack -> stack.getCount() + " × " + describeStack(stack)).sorted().toList();
        return items.isEmpty() ? "nothing" : String.join("; ", items);
    }

    private static String describeStack(ItemStack stack) {
        Float purity = stack.get(ModDataComponents.PURITY.get());
        Identifier item = itemId(stack);
        return purity == null ? item.toString() : String.format(Locale.ROOT, "%s, purity %.2f (grade %s)", item, purity,
                MaterialGrade.fromPurity(purity));
    }

    private static Map<Identifier, Long> counts(List<ItemStack> stacks) {
        Map<Identifier, Long> counts = new TreeMap<>();
        for (ItemStack stack : stacks) {
            if (!stack.isEmpty()) add(counts, itemId(stack), stack.getCount());
        }
        return counts;
    }

    private static void add(Map<Identifier, Long> counts, Identifier item, long amount) {
        if (counts.merge(item, amount, Long::sum) == 0) counts.remove(item);
    }

    private static String describeCounts(Map<Identifier, Long> counts) {
        return counts.isEmpty() ? "nothing" : String.join(", ", counts.entrySet().stream()
                .map(entry -> entry.getValue() + " × " + entry.getKey()).toList());
    }

    private static Identifier itemId(ItemStack item) {
        return BuiltInRegistries.ITEM.getKey(item.getItem());
    }

    private static boolean sameInventory(ServerPlayer source, ServerPlayer copy) {
        for (int slot = 0; slot < source.getInventory().getContainerSize(); slot++) {
            if (!ItemStack.matches(source.getInventory().getItem(slot), copy.getInventory().getItem(slot))) return false;
        }
        return true;
    }

    private static Map<StackContents, Integer> stackTotals(List<ItemStack> stacks) {
        var result = new HashMap<StackContents, Integer>();
        for (ItemStack stack : stacks) result.merge(new StackContents(stack), stack.getCount(), Integer::sum);
        return result;
    }

    private static List<ItemStack> inventoryOf(ServerPlayer user) {
        var inventory = new ArrayList<ItemStack>();
        for (int slot = 0; slot < user.getInventory().getContainerSize(); slot++) {
            inventory.add(user.getInventory().getItem(slot));
        }
        return inventory;
    }

    private static boolean matches(BlockState state, Scenario.Condition condition) {
        if (condition.block() != null && !BuiltInRegistries.BLOCK.getKey(state.getBlock()).equals(condition.block())) return false;
        var properties = new HashMap<String, String>();
        state.getValues().forEach(property -> properties.put(property.property().getName(), property.valueName()));
        return condition.properties().entrySet().stream().allMatch(entry -> entry.getValue().equals(properties.get(entry.getKey())));
    }

    private static <T extends Comparable<T>> BlockState setProperty(BlockState state, Property<T> property, String value) {
        return state.setValue(property, property.getValue(value).orElseThrow(
                () -> new IllegalArgumentException("Invalid value " + value + " for " + property.getName())));
    }

    private static <T> T lookup(Registry<T> registry, Identifier id) {
        return registry.getOptional(id).orElseThrow(() -> new IllegalArgumentException("Unknown " + registry.key().identifier() + " " + id));
    }

    private BlockPos relative(String target) {
        return scenario.blocks().get(target).pos();
    }

    private BlockPos absolute(BlockPos relative) {
        return helper.absolutePos(relative);
    }

    private void checkBounds(BlockPos relative) {
        if (!helper.getBounds().contains(Vec3.atCenterOf(absolute(relative)))) {
            throw new IllegalArgumentException("Position is outside the test area: " + relative.toShortString());
        }
    }

    /** A survival player with an embedded connection so the actual overlay and inventory packets are sent. */
    private ServerPlayer labPlayer(String name) {
        UUID uuid = UUID.randomUUID();
        var profile = new GameProfile(uuid, "lab-" + uuid.toString().substring(0, 12));
        var cookie = CommonListenerCookie.createInitial(profile, false);
        var user = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
        var connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, user, cookie);
        players.add(user);
        recorder.trackPlayer(user, name);
        user.setGameMode(GameType.SURVIVAL);
        // Keep the embedded client in tracking range but clear of blocks and drops in the fixture.
        user.setNoGravity(true);
        user.teleportTo(origin.getX() + 0.5, origin.getY() + 8.0, origin.getZ() + 0.5);
        return user;
    }

    private record Target(String name, BlockPos pos) {}

    private record DetachedSnapshot(BlockEntityType<?> type, BlockState state, CompoundTag data) {}

    private record Balance(Map<Identifier, Long> consumed, Map<Identifier, Long> produced,
                           Map<Identifier, Long> expected, Map<Identifier, Long> actual) {}

    /** Stack grouping ignores stack size but keeps every data component. */
    private record StackContents(ItemStack stack) {
        @Override
        public boolean equals(Object object) {
            return object instanceof StackContents other && ItemStack.isSameItemSameComponents(stack, other.stack);
        }

        @Override
        public int hashCode() {
            return ItemStack.hashItemAndComponents(stack);
        }
    }

    private static final class Replay {
        private final String name;
        private final int tick;
        private final Map<BlockPos, BlockPos> copies;
        private final ServerPlayer player;
        private final Map<String, Target> targets = new LinkedHashMap<>();
        private int eventStart;
        private int compared;
        private String failure;

        private Replay(String name, int tick, Map<BlockPos, BlockPos> copies, ServerPlayer player) {
            this.name = name;
            this.tick = tick;
            this.copies = copies;
            this.player = player;
        }

        private void fail(String detail) {
            if (failure == null) failure = detail;
        }
    }

    private record Rule(String name, boolean passed, String detail) {
        @Override
        public String toString() {
            return "%s: %s (%s)".formatted(name, passed ? "PASS" : "FAIL", detail);
        }
    }
}
