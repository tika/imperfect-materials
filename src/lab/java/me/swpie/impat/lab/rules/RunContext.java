package me.swpie.impat.lab.rules;

import com.google.gson.JsonObject;
import me.swpie.impat.lab.Scenario;
import net.minecraft.core.BlockPos;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.ItemStack;

import java.util.List;
import java.util.Map;

/** What a rule may observe about the run in progress. Positions are absolute unless named relative. */
public interface RunContext {
    Scenario scenario();

    /** The run's name: the scenario name, or {@code <scenario>/<probe>} for a derived run. */
    String runName();

    GameTestHelper helper();

    ServerLevel level();

    /** The scenario's main player. */
    ServerPlayer player();

    /** Ticks since the run started. */
    int now();

    BlockPos absolute(BlockPos relative);

    /** Named blocks, scenario and replay copies alike, by absolute position. */
    Map<BlockPos, String> tracked();

    /** Item counts at the start of the run. */
    Map<Identifier, Long> initialCounts();

    /** Every stack the primary fixture holds: the player's inventory, its loose drops and its containers. */
    List<ItemStack> primaryItems();

    List<Replay> replays();

    /** What the main player's client knows, from the packets sent to it; null if the run has no client view. */
    ClientView clientView();

    /** Recorded events for one target from an event index, positioned relative to {@code base}, for comparison. */
    List<JsonObject> comparableEvents(int start, String target, BlockPos base);
}
