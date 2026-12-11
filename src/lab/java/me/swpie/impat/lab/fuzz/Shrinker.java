package me.swpie.impat.lab.fuzz;

import com.google.gson.JsonObject;
import me.swpie.impat.lab.fuzz.Program.Block;
import me.swpie.impat.lab.fuzz.Program.Step;
import me.swpie.impat.lab.fuzz.Program.Supply;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

/**
 * Greedy delta debugging over a failing {@link Program}. Each pass proposes smaller programs: fewer actions
 * (in halving chunks, then one at a time), fewer blocks, fewer inventory stacks, smaller counts, and actions moved
 * earlier. Candidates the model rejects are skipped. The rest run in parallel batches; the first candidate in
 * proposal order that still fails the same rule becomes the new program, and the passes start again.
 * It stops when no candidate fails, or when the run budget is spent.
 */
final class Shrinker {
    record Result(Program program, JsonObject json, int runs, boolean budgetSpent) {}

    private final Function<JsonObject, CompletableFuture<Arena.Outcome>> runner;
    private final Function<Program, JsonObject> serialise;
    private final String rule;
    private final int batch;
    private final int budget;
    private final Set<String> tried = new HashSet<>();
    private Program current;
    private int runs;

    private Shrinker(Function<JsonObject, CompletableFuture<Arena.Outcome>> runner, Function<Program, JsonObject> serialise,
                     Program program, String rule, int batch, int budget) {
        this.runner = runner;
        this.serialise = serialise;
        this.current = program;
        this.rule = rule;
        this.batch = batch;
        this.budget = budget;
    }

    /** {@code serialise} returns null for programs the model rejects. */
    static CompletableFuture<Result> shrink(Function<JsonObject, CompletableFuture<Arena.Outcome>> runner,
                                            Function<Program, JsonObject> serialise,
                                            Program program, String rule, int batch, int budget) {
        var shrinker = new Shrinker(runner, serialise, program, rule, batch, budget);
        shrinker.tried.add(Program.hash(serialise.apply(program)));
        return shrinker.round(shrinker.candidates(), 0);
    }

    private CompletableFuture<Result> round(List<Program> candidates, int from) {
        if (runs >= budget) return CompletableFuture.completedFuture(done(true));
        var chosen = new ArrayList<Program>();
        var futures = new ArrayList<CompletableFuture<Arena.Outcome>>();
        int next = from;
        while (next < candidates.size() && chosen.size() < Math.min(batch, budget - runs)) {
            Program candidate = candidates.get(next++);
            JsonObject json = serialise.apply(candidate);
            if (json == null || !tried.add(Program.hash(json))) continue;
            chosen.add(candidate);
            futures.add(runner.apply(json));
        }
        if (chosen.isEmpty()) return CompletableFuture.completedFuture(done(false));
        runs += chosen.size();
        int resume = next;
        return CompletableFuture.allOf(futures.toArray(CompletableFuture[]::new)).thenCompose(ignored -> {
            for (int i = 0; i < chosen.size(); i++) {
                if (futures.get(i).join().fails(rule)) {
                    current = chosen.get(i);
                    return round(candidates(), 0);
                }
            }
            return round(candidates, resume);
        });
    }

    private Result done(boolean budgetSpent) {
        return new Result(current, serialise.apply(current), runs, budgetSpent);
    }

    /** Smaller variants of the current program, most promising first. */
    private List<Program> candidates() {
        Program p = current;
        var out = new ArrayList<Program>();
        List<Step> steps = p.steps();
        for (int chunk = Math.max(1, steps.size() / 2); ; chunk /= 2) {
            for (int start = 0; start < steps.size(); start += chunk) {
                var kept = new ArrayList<Step>(steps.subList(0, start));
                kept.addAll(steps.subList(Math.min(steps.size(), start + chunk), steps.size()));
                if (!kept.isEmpty()) out.add(new Program(p.blocks(), p.inventory(), kept));
            }
            if (chunk == 1) break;
        }
        for (Block block : p.blocks()) {
            var blocks = new ArrayList<>(p.blocks());
            blocks.remove(block);
            if (blocks.isEmpty()) continue;
            var kept = steps.stream().filter(step -> p.owner(step.target()) != block).toList();
            if (!kept.isEmpty()) out.add(new Program(blocks, p.inventory(), kept));
        }
        for (Supply supply : p.inventory()) {
            var inventory = new ArrayList<>(p.inventory());
            inventory.remove(supply);
            out.add(new Program(p.blocks(), inventory, steps));
        }
        for (int i = 0; i < p.inventory().size(); i++) {
            Supply supply = p.inventory().get(i);
            for (int count : new int[]{1, supply.count() / 2, supply.count() - 1}) {
                if (count < 1 || count >= supply.count()) continue;
                var inventory = new ArrayList<>(p.inventory());
                inventory.set(i, new Supply(supply.slot(), supply.item(), count));
                out.add(new Program(p.blocks(), inventory, steps));
            }
        }
        if (!steps.isEmpty() && steps.getFirst().at() > 1) out.add(shift(p, 0, steps.getFirst().at() - 1));
        for (int i = 0; i < steps.size(); i++) {
            int gap = steps.get(i).at() - (i == 0 ? 1 : steps.get(i - 1).at());
            if (gap > 0) {
                out.add(shift(p, i, gap));
                if (gap > 1) out.add(shift(p, i, gap / 2));
                out.add(shift(p, i, 1));
            }
        }
        for (int i = 0; i < steps.size(); i++) {
            Step step = steps.get(i);
            if (step.type().equals("sneak_use")) {
                var changed = new ArrayList<>(steps);
                changed.set(i, new Step("use", step.target(), step.at(), step.slot(), step.into()));
                out.add(new Program(p.blocks(), p.inventory(), changed));
            }
        }
        // Not smaller, but canonical: the same bug found from different seeds shrinks to the same file.
        out.add(renamed(p));
        out.add(renumbered(p));
        out.add(translated(p));
        return out;
    }

    /** Blocks named b0, b1, ... in order. */
    private static Program renamed(Program p) {
        var names = new HashMap<String, String>();
        var blocks = new ArrayList<Block>();
        for (Block block : p.blocks()) {
            String name = "b" + blocks.size();
            names.put(block.name(), name);
            names.put(Program.anvil(block.name()), Program.anvil(name));
            blocks.add(new Block(name, block.kind(), block.pos()));
        }
        var steps = p.steps().stream().map(step -> new Step(step.type(), names.getOrDefault(step.target(), step.target()),
                step.at(), step.slot(), step.into())).toList();
        return new Program(blocks, p.inventory(), steps);
    }

    /** Stacks in slots 0, 1, ... in order; actions that use an empty slot use the first slot after them. */
    private static Program renumbered(Program p) {
        int[] map = new int[9];
        Arrays.fill(map, p.inventory().size());
        var inventory = new ArrayList<Supply>();
        for (Supply supply : p.inventory()) {
            map[supply.slot()] = inventory.size();
            inventory.add(new Supply(inventory.size(), supply.item(), supply.count()));
        }
        var steps = p.steps().stream().map(step -> new Step(step.type(), step.target(), step.at(),
                step.slot() >= 0 && step.slot() < 9 ? Math.min(map[step.slot()], 8) : step.slot(), step.into())).toList();
        return new Program(p.blocks(), inventory, steps);
    }

    /** Everything moved as close to the arena's corner as it goes. */
    private static Program translated(Program p) {
        int minX = Integer.MAX_VALUE;
        int minY = Integer.MAX_VALUE;
        int minZ = Integer.MAX_VALUE;
        var cells = new ArrayList<Kind.Cell>();
        for (Block block : p.blocks()) cells.add(block.pos());
        for (Step step : p.steps()) if (step.into() != null) cells.add(step.into());
        for (Kind.Cell cell : cells) {
            minX = Math.min(minX, cell.x());
            minY = Math.min(minY, cell.y());
            minZ = Math.min(minZ, cell.z());
        }
        Kind.Cell by = new Kind.Cell(-minX, -minY, -minZ);
        var blocks = p.blocks().stream().map(block -> new Block(block.name(), block.kind(), block.pos().plus(by))).toList();
        var steps = p.steps().stream().map(step -> new Step(step.type(), step.target(), step.at(), step.slot(),
                step.into() == null ? null : step.into().plus(by))).toList();
        return new Program(blocks, p.inventory(), steps);
    }

    /** Moves step {@code from} and everything after it {@code by} ticks earlier. */
    private static Program shift(Program p, int from, int by) {
        var steps = new ArrayList<Step>();
        for (int i = 0; i < p.steps().size(); i++) {
            Step step = p.steps().get(i);
            steps.add(i < from ? step : step.withAt(step.at() - by));
        }
        return new Program(p.blocks(), p.inventory(), steps);
    }
}
