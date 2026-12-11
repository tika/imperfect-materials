package me.swpie.impat.lab.rules;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;

import java.util.LinkedHashMap;
import java.util.Map;

/** A save_reload copy that must keep behaving like its source. Positions are relative to the test origin. */
public final class Replay {
    public record Target(String name, BlockPos pos) {}

    private final String name;
    private final int tick;
    private final Map<BlockPos, BlockPos> copies;
    private final ServerPlayer player;
    private final Map<String, Target> targets = new LinkedHashMap<>();
    private int eventStart;
    private int compared;
    private String failure;

    public Replay(String name, int tick, Map<BlockPos, BlockPos> copies, ServerPlayer player) {
        this.name = name;
        this.tick = tick;
        this.copies = copies;
        this.player = player;
    }

    public String name() {
        return name;
    }

    public int tick() {
        return tick;
    }

    /** Source position to copy position. */
    public Map<BlockPos, BlockPos> copies() {
        return copies;
    }

    public ServerPlayer player() {
        return player;
    }

    /** Scenario block name to its copy. */
    public Map<String, Target> targets() {
        return targets;
    }

    public int eventStart() {
        return eventStart;
    }

    public void eventStart(int index) {
        eventStart = index;
    }

    public int compared() {
        return compared;
    }

    void compared(int count) {
        compared = count;
    }

    public String failure() {
        return failure;
    }

    public void fail(String detail) {
        if (failure == null) failure = detail;
    }
}
