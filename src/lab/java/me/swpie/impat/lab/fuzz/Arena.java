package me.swpie.impat.lab.fuzz;

import com.google.gson.JsonObject;
import me.swpie.impat.lab.Scenario;
import me.swpie.impat.lab.ScenarioRunner;
import me.swpie.impat.lab.ScenarioRunner.RuleResult;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInfo;
import net.minecraft.gametest.framework.GameTestInstance;
import net.minecraft.gametest.framework.RetryOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.phys.AABB;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.concurrent.CompletableFuture;

/**
 * Runs many scenarios in one server, several at a time, each in its own copy of the empty Lab structure.
 * Slots are reused: a finished slot is cleared and gets the next queued scenario. Everything happens on the
 * server thread; {@link #tick()} is called once per server tick.
 */
final class Arena {
    /** Far enough apart that players and effects of neighbouring slots stay out of each other's recordings. */
    private static final int SPACING = 40;
    private static final Map<BlockPos, Job> STARTING = new HashMap<>();

    private final ServerLevel level;
    private final Holder.Reference<GameTestInstance> caseTest;
    private final Slot[] slots;
    private final Queue<Job> queue = new ArrayDeque<>();
    private int started;

    Arena(ServerLevel level, Holder.Reference<GameTestInstance> caseTest, BlockPos corner, int parallel) {
        this.level = level;
        this.caseTest = caseTest;
        this.slots = new Slot[parallel];
        int columns = (int) Math.ceil(Math.sqrt(parallel));
        for (int i = 0; i < parallel; i++) {
            slots[i] = new Slot(i, corner.offset((i % columns) * SPACING, 0, (i / columns + 1) * SPACING));
        }
    }

    int parallel() {
        return slots.length;
    }

    int started() {
        return started;
    }

    /** The result of one run: the rule results, or a single failed scenario_execution. */
    record Outcome(List<RuleResult> results) {
        List<String> failedRules() {
            return results.stream().filter(result -> !result.passed()).map(RuleResult::name).toList();
        }

        boolean fails(String rule) {
            return failedRules().contains(rule);
        }

        String describeFailures() {
            return String.join("; ", results.stream().filter(result -> !result.passed())
                    .map(result -> result.name() + ": " + result.detail()).toList());
        }
    }

    CompletableFuture<Outcome> submit(JsonObject scenario) {
        var job = new Job(scenario, new CompletableFuture<>());
        queue.add(job);
        return job.result;
    }

    /** Called by the fuzz_case test function when a slot's GameTest starts. */
    static void startCase(GameTestHelper helper) {
        Job job = STARTING.remove(helper.absolutePos(BlockPos.ZERO));
        if (job == null) throw new IllegalStateException("No fuzz case queued at " + helper.absolutePos(BlockPos.ZERO));
        ScenarioRunner.run(job.scenario, helper, results -> job.result.complete(new Outcome(results)));
    }

    void tick() {
        for (Slot slot : slots) {
            if (slot.info != null && slot.info.isDone()) finish(slot);
            if (slot.info == null && !queue.isEmpty()) start(slot, queue.poll());
        }
        for (Slot slot : slots) {
            if (slot.info != null) slot.info.tick(null);
        }
    }

    private void start(Slot slot, Job job) {
        started++;
        slot.job = job;
        try {
            job.scenario = Scenario.fromJson("fuzz_slot_" + slot.index, job.json);
        } catch (RuntimeException e) {
            job.result.complete(crash("invalid scenario: " + e.getMessage()));
            slot.job = null;
            return;
        }
        // Items that fell outside the structure on an earlier run.
        AABB around = new AABB(slot.corner).inflate(SPACING / 2.0 - 2);
        level.getEntities(EntityTypes.ITEM, around, entity -> true).forEach(net.minecraft.world.entity.Entity::discard);
        var info = new GameTestInfo(caseTest, Rotation.NONE, level, RetryOptions.noRetries());
        info.setTestBlockPos(slot.corner);
        if (info.prepareTestStructure() == null) {
            job.result.complete(crash("could not place the test structure"));
            slot.job = null;
            return;
        }
        STARTING.put(info.getTestOrigin(), job);
        info.startExecution(0);
        slot.info = info;
    }

    private void finish(Slot slot) {
        GameTestInfo info = slot.info;
        STARTING.remove(info.getTestOrigin());
        if (!slot.job.result.isDone()) {
            String error = info.getError() == null ? "the run ended without rule results"
                    : info.getError().getDescription().getString();
            slot.job.result.complete(crash(error));
        }
        slot.info = null;
        slot.job = null;
    }

    private static Outcome crash(String message) {
        return new Outcome(List.of(new RuleResult("scenario_execution", false, message)));
    }

    private static final class Slot {
        final int index;
        final BlockPos corner;
        GameTestInfo info;
        Job job;

        Slot(int index, BlockPos corner) {
            this.index = index;
            this.corner = corner;
        }
    }

    private static final class Job {
        final JsonObject json;
        final CompletableFuture<Outcome> result;
        Scenario scenario;

        Job(JsonObject json, CompletableFuture<Outcome> result) {
            this.json = json;
            this.result = result;
        }
    }

    static List<Outcome> outcomes(List<CompletableFuture<Outcome>> futures) {
        var list = new ArrayList<Outcome>();
        for (var future : futures) list.add(future.join());
        return list;
    }
}
