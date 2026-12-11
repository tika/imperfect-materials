package me.swpie.impat.lab.fuzz;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import me.swpie.impat.lab.fuzz.Generator.Vocabulary;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.gametest.framework.GameTestInstance;
import org.slf4j.Logger;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeMap;
import java.util.concurrent.CompletableFuture;

/**
 * The fuzz GameTest. It runs campaigns of generated scenarios through an {@link Arena}, shrinks failures,
 * writes the shrunk scenarios and a summary, then passes or fails as one test. Settings come from system
 * properties set by gradle/lab-fuzz.gradle (see docs/lab/fuzz.md).
 */
final class FuzzDriver {
    static final Logger LOGGER = LogUtils.getLogger();
    private static FuzzDriver active;
    private static final int SELF_TEST_MAX_SIZE = 6;

    private final GameTestHelper helper;
    private final Arena arena;
    private final Settings settings;
    private final StringBuilder summary = new StringBuilder();
    private final List<String> problems = new ArrayList<>();
    private final long startNanos = System.nanoTime();

    record Settings(long seed, int runs, Integer index, boolean mod, boolean selfTest, long selfTestSeed, int selfTestRuns,
                    int parallel, int shrinkBudget, int shrinkPerRule, Set<Kind> excluded, String replay,
                    Path projectDir, Path outputDir) {
        static Settings fromSystem() {
            String index = System.getProperty("lab.fuzz.index", "");
            return new Settings(Long.parseLong(System.getProperty("lab.fuzz.seed", "1")),
                    Integer.getInteger("lab.fuzz.runs", 100),
                    index.isBlank() ? null : Integer.valueOf(index),
                    Boolean.parseBoolean(System.getProperty("lab.fuzz.mod", "true")),
                    Boolean.getBoolean("lab.fuzz.selftest"),
                    Long.parseLong(System.getProperty("lab.fuzz.selftestSeed", "7")),
                    Integer.getInteger("lab.fuzz.selftestRuns", 40),
                    Integer.getInteger("lab.fuzz.parallel", 8),
                    Integer.getInteger("lab.fuzz.shrinkBudget", 240),
                    Integer.getInteger("lab.fuzz.shrinkPerRule", 1),
                    parseKinds(System.getProperty("lab.fuzz.exclude", "")),
                    System.getProperty("lab.fuzz.replay", ""),
                    Path.of(System.getProperty("lab.projectDir", ".")),
                    Path.of(System.getProperty("lab.fuzz.outputDir", "lab-fuzz")));
        }
    }

    private static Set<Kind> parseKinds(String names) {
        var kinds = EnumSet.noneOf(Kind.class);
        for (String name : names.split(",")) {
            if (!name.isBlank()) kinds.add(Kind.valueOf(name.strip().toUpperCase(Locale.ROOT)));
        }
        return kinds;
    }

    private FuzzDriver(GameTestHelper helper, Holder.Reference<GameTestInstance> caseTest, Settings settings) {
        this.helper = helper;
        this.settings = settings;
        BlockPos corner = helper.absolutePos(BlockPos.ZERO).offset(0, 0, 8);
        this.arena = new Arena(helper.getLevel(), caseTest, corner, settings.parallel());
    }

    static void start(GameTestHelper helper, Holder.Reference<GameTestInstance> caseTest) {
        if (active != null) throw new IllegalStateException("A fuzz driver is already running");
        active = new FuzzDriver(helper, caseTest, Settings.fromSystem());
        active.run();
    }

    static void tick() {
        if (active == null) return;
        try {
            active.arena.tick();
        } catch (RuntimeException e) {
            LOGGER.error("[fuzz] driver crashed", e);
            active.problems.add("driver crashed: " + e);
            active.end();
        }
    }

    private void run() {
        summary.append("# Lab fuzz run\n\n");
        CompletableFuture<Void> work;
        if (!settings.replay().isBlank()) {
            work = replay(Path.of(settings.replay()));
        } else {
            work = CompletableFuture.completedFuture(null);
            if (settings.selfTest()) {
                work = work.thenCompose(ignored -> campaign(new Campaign("self-test (planted bug)", Vocabulary.PLANTED,
                        settings.selfTestSeed(), settings.selfTestRuns(), null, true)));
            }
            if (settings.mod()) {
                work = work.thenCompose(ignored -> campaign(new Campaign("mod", Vocabulary.MOD, settings.seed(),
                        settings.runs(), settings.index(), false)));
            }
        }
        work.whenComplete((ignored, error) -> {
            if (error != null) {
                LOGGER.error("[fuzz] campaign failed", error);
                problems.add("campaign failed: " + error);
            }
            end();
        });
    }

    private void end() {
        if (active != this) return;
        active = null;
        summary.append("\nTotal time: %.1f s; %d scenario runs.\n".formatted(seconds(startNanos), arena.started()));
        if (!problems.isEmpty()) {
            summary.append("\n## Result: FAIL\n\n");
            problems.forEach(problem -> summary.append("- ").append(problem).append("\n"));
        } else {
            summary.append("\n## Result: PASS\n");
        }
        write(settings.outputDir().resolve("summary.md"), summary.toString());
        LOGGER.info("[fuzz] {} ({} problems); summary in {}", problems.isEmpty() ? "passed" : "failed", problems.size(),
                settings.outputDir().resolve("summary.md"));
        if (problems.isEmpty()) {
            helper.succeed();
        } else {
            String message = String.join("; ", problems);
            helper.runAtTickTime(helper.getTick() + 1, () -> helper.fail(message));
        }
    }

    private record Campaign(String name, Vocabulary vocabulary, long seed, int runs, Integer onlyIndex, boolean planted) {}

    private record Run(int index, Program program, Arena.Outcome outcome) {}

    private CompletableFuture<Void> campaign(Campaign campaign) {
        long started = System.nanoTime();
        int first = campaign.onlyIndex() == null ? 0 : campaign.onlyIndex();
        int count = campaign.onlyIndex() == null ? campaign.runs() : 1;
        var futures = new ArrayList<CompletableFuture<Run>>();
        for (int index = first; index < first + count; index++) {
            int i = index;
            Program program = Generator.generate(campaign.seed(), i, campaign.vocabulary(),
                    campaign.planted() ? Set.of() : settings.excluded());
            JsonObject json = serialise(program, "fuzz seed %d index %d".formatted(campaign.seed(), i), null);
            if (campaign.onlyIndex() != null) {
                write(settings.outputDir().resolve("case-%d-%d.json".formatted(campaign.seed(), i)), Program.pretty(json));
            }
            futures.add(arena.submit(json).thenApply(outcome -> new Run(i, program, outcome)));
        }
        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).thenCompose(ignored -> {
            double runSeconds = seconds(started);
            List<Run> runs = futures.stream().map(CompletableFuture::join).toList();
            var failures = new LinkedHashMap<String, List<Run>>();
            for (Run run : runs) {
                List<String> failed = run.outcome().failedRules();
                if (!failed.isEmpty()) failures.computeIfAbsent(failed.getFirst(), rule -> new ArrayList<>()).add(run);
            }
            double average = runs.stream().mapToInt(run -> run.program().size()).average().orElse(0);
            summary.append("## Campaign: %s\n\n".formatted(campaign.name()));
            summary.append("- Seed %d, %s, vocabulary %s\n".formatted(campaign.seed(), campaign.onlyIndex() == null
                    ? "indices 0.." + (count - 1) : "index " + first, campaign.vocabulary().name().toLowerCase(Locale.ROOT)));
            summary.append("- Runs: %d in %.1f s (%.1f scenarios/s, %d in parallel); average size %.1f\n".formatted(
                    count, runSeconds, count / Math.max(runSeconds, 1e-9), arena.parallel(), average));
            summary.append("- Failures: %d%s\n".formatted(failures.values().stream().mapToInt(List::size).sum(),
                    failures.isEmpty() ? "" : " (" + String.join(", ", failures.entrySet().stream()
                            .map(entry -> entry.getKey() + " ×" + entry.getValue().size()).toList()) + ")"));
            for (var entry : failures.entrySet()) {
                var kinds = new TreeMap<String, Integer>();
                for (Run run : entry.getValue()) {
                    run.program().blocks().stream().map(block -> block.kind().name().toLowerCase(Locale.ROOT)).distinct()
                            .forEach(kind -> kinds.merge(kind, 1, Integer::sum));
                }
                summary.append("  - %s: indices %s%s; runs with each block kind: %s\n".formatted(entry.getKey(),
                        String.join(", ", entry.getValue().stream().limit(20).map(run -> String.valueOf(run.index())).toList()),
                        entry.getValue().size() > 20 ? ", ..." : "", kinds));
            }
            if (!settings.excluded().isEmpty() && !campaign.planted()) {
                summary.append("- Excluded block kinds: %s\n".formatted(settings.excluded()));
            }
            CompletableFuture<Void> shrinking = CompletableFuture.completedFuture(null);
            for (var entry : failures.entrySet()) {
                for (Run run : entry.getValue().stream().limit(settings.shrinkPerRule()).toList()) {
                    shrinking = shrinking.thenCompose(done -> shrink(campaign, entry.getKey(), run));
                }
            }
            return shrinking.thenRun(() -> {
                if (campaign.planted() && !failures.containsKey("save_reload_consistency")) {
                    problems.add("self-test: the planted bug was not found in %d runs from seed %d"
                            .formatted(count, campaign.seed()));
                }
                summary.append("\n");
            });
        });
    }

    private CompletableFuture<Void> shrink(Campaign campaign, String rule, Run run) {
        long started = System.nanoTime();
        // Confirm the failure reproduces before spending runs on it.
        JsonObject original = serialise(run.program(), "", null);
        return arena.submit(original).thenCompose(again -> {
            if (!again.fails(rule)) {
                summary.append("- %s at index %d did not fail again: flaky, not shrunk\n".formatted(rule, run.index()));
                problems.add("flaky failure of %s at seed %d index %d".formatted(rule, campaign.seed(), run.index()));
                return CompletableFuture.completedFuture(null);
            }
            return Shrinker.shrink(arena::submit, program -> serialise(program, "", null), run.program(), rule,
                    arena.parallel(), settings.shrinkBudget()).thenCompose(result -> {
                Program shrunk = result.program();
                String comment = ("Found by the Lab fuzzer: seed %d, index %d (vocabulary %s), failing rule %s. "
                        + "Original size: %s. Shrunk in %d runs to: %s. Reproduce the original with "
                        + "./gradlew labFuzz -Pseed=%d -Pindex=%d%s").formatted(campaign.seed(), run.index(),
                        campaign.vocabulary().name().toLowerCase(Locale.ROOT), rule, run.program().describeSize(),
                        result.runs(), shrunk.describeSize(), campaign.seed(), run.index(),
                        campaign.planted() ? " -Pselftest=true -Pmod=false" : "");
                JsonObject json = serialise(shrunk, "Shrunk fuzz failure of " + rule + ".", comment);
                String name = rule + "-" + Program.hash(json) + ".json";
                Path directory = campaign.planted() ? settings.outputDir().resolve("selftest")
                        : settings.projectDir().resolve("lab/scenarios/found");
                Path file = directory.resolve(name);
                boolean known = !campaign.planted() && Files.exists(file);
                if (!known) write(file, Program.pretty(json));
                // Re-run the shrunk scenario once more to report its failure text.
                return arena.submit(json).thenAccept(last -> {
                    summary.append("- Shrunk %s (seed %d, index %d) in %d runs, %.1f s%s:\n".formatted(rule, campaign.seed(),
                            run.index(), result.runs(), seconds(started), result.budgetSpent() ? " (budget spent)" : ""));
                    summary.append("  - before: size %d (%s)\n".formatted(run.program().size(), run.program().describeSize()));
                    summary.append("  - after: size %d (%s)\n".formatted(shrunk.size(), shrunk.describeSize()));
                    summary.append("  - %s: %s\n".formatted(known ? "known, already in" : "written to",
                            settings.projectDir().relativize(file.toAbsolutePath())));
                    summary.append("  - failure: %s\n".formatted(last.describeFailures().replace("\n", " ")));
                    if (!campaign.planted() && !known) {
                        problems.add("new failure of %s: seed %d index %d, shrunk to %s".formatted(rule, campaign.seed(),
                                run.index(), settings.projectDir().relativize(file.toAbsolutePath())));
                    }
                    if (campaign.planted() && !last.fails(rule)) {
                        problems.add("self-test: the shrunk scenario no longer fails " + rule);
                    }
                    // The smallest scenario that shows the planted bug: the box, one item, insert, reload, break.
                    if (campaign.planted() && shrunk.size() > SELF_TEST_MAX_SIZE) {
                        problems.add("self-test: shrinking stopped at size %d, expected at most %d"
                                .formatted(shrunk.size(), SELF_TEST_MAX_SIZE));
                    }
                });
            });
        });
    }

    private CompletableFuture<Void> replay(Path path) {
        Path file = path.isAbsolute() ? path : settings.projectDir().resolve(path);
        JsonObject json;
        try {
            json = JsonParser.parseString(Files.readString(file, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        summary.append("## Replay: %s\n\n".formatted(settings.projectDir().relativize(file.toAbsolutePath())));
        return arena.submit(json).thenAccept(outcome -> {
            outcome.results().forEach(result -> summary.append("- %s: %s (%s)\n".formatted(
                    result.name(), result.passed() ? "PASS" : "FAIL", result.detail())));
            if (!outcome.failedRules().isEmpty()) problems.add("replay failed: " + String.join(", ", outcome.failedRules()));
        });
    }

    /** The scenario JSON, or null when the model rejects the program. */
    private static JsonObject serialise(Program program, String description, String comment) {
        Model.Evaluation evaluation = Model.evaluate(program);
        if (!evaluation.valid()) return null;
        return program.toJson(evaluation, description, comment);
    }

    private static double seconds(long since) {
        return (System.nanoTime() - since) / 1e9;
    }

    private static void write(Path file, String text) {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, text, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
