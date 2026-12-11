package me.swpie.impat.lab.rules;

import com.google.gson.JsonObject;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Every block entity's saved data reloads unchanged into a fresh, unattached instance, as when a chunk
 * loads, and every save_reload copy keeps behaving like its source.
 */
public final class SaveReloadRule implements LabRule {
    public static final String NAME = "save_reload_consistency";

    private final Map<BlockPos, DetachedSnapshot> lastSaved = new HashMap<>();
    private final Set<BlockPos> checkedPositions = new HashSet<>();
    private int checkedSaves;
    private String detachedFailure;

    @Override
    public String name() {
        return NAME;
    }

    public boolean detachedFailed() {
        return detachedFailure != null;
    }

    /** Uses an unattached instance, as when a chunk loads its saved entities. */
    @Override
    public void observe(RunContext run) {
        var level = run.level();
        run.helper().forEveryBlockInStructure(relative -> {
            BlockPos pos = run.absolute(relative);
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
                    fail(run, relative, "could not create a fresh instance");
                    return;
                }
                fresh.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(),
                        snapshot.data().copy()));
                if (!snapshot.data().equals(fresh.saveWithoutMetadata(level.registryAccess()))) {
                    fail(run, relative, "saved data changed");
                }
            } catch (RuntimeException failure) {
                fail(run, relative, failure.toString());
            }
        });
    }

    private void fail(RunContext run, BlockPos relative, String message) {
        if (detachedFailure == null) {
            detachedFailure = "detached reload at " + relative.toShortString() + " on tick " + run.now() + ": " + message;
        }
    }

    @Override
    public RuleResult evaluate(RunContext run) {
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
        for (Replay replay : run.replays()) {
            int compared = 0;
            for (var target : replay.targets().entrySet()) {
                List<JsonObject> original = run.comparableEvents(replay.eventStart(), target.getKey(),
                        run.absolute(run.scenario().blocks().get(target.getKey()).pos()));
                List<JsonObject> reloaded = run.comparableEvents(replay.eventStart(), target.getValue().name(),
                        run.absolute(target.getValue().pos()));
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
            replay.compared(compared);
            passed &= replay.failure() == null;
            results.add("%s at tick %d: %s".formatted(replay.name(), replay.tick(), replay.failure() == null
                    ? "saved data reloads unchanged; " + compared + " subsequent events match; replay results match"
                    : replay.failure()));
        }
        return new RuleResult(NAME, passed, String.join("; ", results));
    }

    private record DetachedSnapshot(BlockEntityType<?> type, BlockState state, CompoundTag data) {}
}
