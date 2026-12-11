package me.swpie.impat.lab;

import com.google.gson.JsonObject;
import com.mojang.authlib.GameProfile;
import io.netty.channel.embedded.EmbeddedChannel;
import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.foundation.MachineEffects;
import me.swpie.impat.foundation.ModDataComponents;
import me.swpie.impat.foundation.block.CopperFurnaceBlock;
import me.swpie.impat.foundation.block.CopperFurnaceEntity;
import me.swpie.impat.foundation.utils.MaterialGrade;
import me.swpie.impat.sim.Furnace;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.CommonListenerCookie;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.TagValueInput;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;

/**
 * Raw malachite fired in a bloomery, with one pump of the bellows, collected by a survival player.
 * A second bloomery is loaded from the first one's saved data mid-run and must finish identically.
 */
final class BloomeryMalachite {
    static final String NAME = "bloomery_malachite";
    static final int MAX_TICKS = 400;

    private static final BlockPos MAIN = new BlockPos(1, 1, 1);
    private static final BlockPos RELOAD = new BlockPos(3, 1, 1);
    private static final int MALACHITE_SLOT = 0;
    private static final int CHARCOAL_SLOT = 1;
    private static final int EMPTY_SLOT = 8;

    private static final int INSPECT_EMPTY = 5;
    private static final int LOAD = 10;
    private static final int FIRE = 20;
    private static final int BELLOWS = 40;
    private static final int INSPECT_FIRING = 60;
    private static final int SAVE_RELOAD = 80;
    /** Single-speed work until the bellows, 50 doubled ticks, then single speed to the end. */
    private static final int EXPECTED_READY = BELLOWS + Furnace.DRAFT_TICKS
            + (Furnace.BLOOM_TICKS - (BELLOWS - FIRE) - 2 * Furnace.DRAFT_TICKS);
    private static final int READY_SLACK = 2;
    private static final String ROUND_TRIP_OK = "saved data reloads unchanged";

    private final GameTestHelper helper;
    private final ServerLevel level;
    private final Recorder recorder;
    private final ServerPlayer player;
    private final BlockPos main;
    private final BlockPos reload;
    private ServerPlayer reloadPlayer;
    private ItemStack reloadBloom = ItemStack.EMPTY;
    private String roundTrip = "not run";
    private boolean finished;

    private BloomeryMalachite(GameTestHelper helper) {
        this.helper = helper;
        this.level = helper.getLevel();
        this.recorder = new Recorder(level);
        this.main = helper.absolutePos(MAIN);
        this.reload = helper.absolutePos(RELOAD);
        this.player = labPlayer("lab-main");
    }

    static void run(GameTestHelper helper) {
        new BloomeryMalachite(helper).start();
    }

    private void start() {
        MachineEffects.setListener(recorder);
        placeBloomery(MAIN);
        recorder.track("main", main);
        player.getInventory().setItem(MALACHITE_SLOT, new ItemStack(ImperfectMaterials.RAW_MALACHITE.get()));
        player.getInventory().setItem(CHARCOAL_SLOT, new ItemStack(Items.CHARCOAL));
        helper.onEachTick(this::tick);
    }

    private void tick() {
        if (finished) return;
        int now = recorder.now();
        switch (now) {
            case INSPECT_EMPTY -> use("inspect empty", player, MAIN, EMPTY_SLOT, false);
            case LOAD -> use("load raw malachite", player, MAIN, MALACHITE_SLOT, false);
            case FIRE -> use("fire with charcoal", player, MAIN, CHARCOAL_SLOT, false);
            case BELLOWS -> use("pump bellows", player, MAIN, EMPTY_SLOT, true);
            case INSPECT_FIRING -> use("inspect while firing", player, MAIN, EMPTY_SLOT, false);
            case SAVE_RELOAD -> saveAndReload();
            default -> {
            }
        }
        recorder.snapshot();
        if (level.getBlockState(main).getValue(CopperFurnaceBlock.READY)) {
            finish(now);
        }
    }

    private void use(String action, ServerPlayer user, BlockPos relative, int slot, boolean sneaking) {
        recorder.action(user == player ? "main" : "reload", action);
        user.getInventory().setSelectedSlot(slot);
        user.setShiftKeyDown(sneaking);
        helper.useBlock(relative, user);
        user.setShiftKeyDown(false);
    }

    /** Saves the main bloomery and loads the data into a fresh block entity in a second bloomery. */
    private void saveAndReload() {
        recorder.action("main", "save and load into a fresh bloomery");
        CompoundTag saved = entity(main).saveWithoutMetadata(level.registryAccess());
        BlockState state = level.getBlockState(main);
        level.setBlock(reload.above(), level.getBlockState(main.above()), Block.UPDATE_ALL);
        level.setBlock(reload, state, Block.UPDATE_ALL);
        CopperFurnaceEntity fresh = new CopperFurnaceEntity(reload, state);
        fresh.loadWithComponents(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), saved));
        level.setBlockEntity(fresh);
        recorder.track("reload", reload);
        roundTrip = saved.equals(fresh.saveWithoutMetadata(level.registryAccess()))
                ? ROUND_TRIP_OK : "saved data changed on reload: " + saved;
    }

    private void finish(int readyTick) {
        finished = true;
        use("collect bloom", player, MAIN, EMPTY_SLOT, false);
        reloadPlayer = labPlayer("lab-reload");
        reloadPlayer.getInventory().setSelectedSlot(EMPTY_SLOT);
        if (level.getBlockState(reload).getOptionalValue(CopperFurnaceBlock.READY).orElse(false)) {
            use("collect bloom", reloadPlayer, RELOAD, EMPTY_SLOT, false);
            reloadBloom = bloomOf(reloadPlayer);
        }
        recorder.snapshot();
        MachineEffects.setListener(null);

        ItemStack bloom = bloomOf(player);
        Float purity = bloom.get(ModDataComponents.PURITY.get());
        List<Rule> rules = List.of(
                new Rule("bloom_purity", purity != null && purity == 0.55F,
                        "expected a copper bloom at purity 0.55, got " + describe(bloom)),
                new Rule("ready_tick", Math.abs(readyTick - EXPECTED_READY) <= READY_SLACK,
                        "ready at tick %d, expected %d ± %d".formatted(readyTick, EXPECTED_READY, READY_SLACK)),
                noDuplication(),
                saveReloadEquivalence(bloom));

        level.getServer().getPlayerList().remove(player);
        level.getServer().getPlayerList().remove(reloadPlayer);

        String summary = summary(readyTick, bloom, rules);
        recorder.write(Reference.runDir(NAME).resolve("timeline.jsonl"));
        Reference.write(Reference.runDir(NAME).resolve("summary.md"), summary);

        List<String> failed = rules.stream().filter(rule -> !rule.passed()).map(Rule::toString).toList();
        if (!failed.isEmpty()) helper.fail("Lab rules failed: " + String.join("; ", failed));
        String mismatch = Reference.check(NAME, summary);
        if (mismatch != null) {
            ImperfectMaterials.LOGGER.error("[lab] {}", mismatch);
            helper.fail("Lab summary does not match lab/references/" + NAME + ".md (diff in the log)");
        }
        helper.succeed();
    }

    private static ItemStack bloomOf(ServerPlayer holder) {
        for (ItemStack stack : holder.getInventory()) {
            if (stack.is(ImperfectMaterials.COPPER_BLOOM.get())) return stack.copy();
        }
        return ItemStack.EMPTY;
    }

    /** One raw malachite and one charcoal become exactly one bloom; nothing else appears or vanishes. */
    private Rule noDuplication() {
        Furnace furnace = entity(main).furnace();
        int malachite = count(ImperfectMaterials.RAW_MALACHITE.get()) + (furnace.charge() != null ? 1 : 0);
        int charcoal = count(Items.CHARCOAL);
        int blooms = count(ImperfectMaterials.COPPER_BLOOM.get()) + (furnace.output() != null ? 1 : 0);
        boolean balanced = malachite == 0 && charcoal == 0 && blooms == 1;
        return new Rule("no_duplication", balanced,
                "in: 1 raw_malachite + 1 charcoal; declared: 1 charge + 1 charcoal -> 1 copper_bloom; "
                        + "left over: %d raw_malachite, %d charcoal; out: %d copper_bloom".formatted(malachite, charcoal, blooms));
    }

    /** Counts an item in the player's inventory and loose in the test area (the reload copy is excluded). */
    private int count(Item item) {
        int loose = helper.getEntities(EntityTypes.ITEM).stream()
                .map(ItemEntity::getItem).filter(stack -> stack.is(item)).mapToInt(ItemStack::getCount).sum();
        return player.getInventory().countItem(item) + loose;
    }

    private Rule saveReloadEquivalence(ItemStack mainBloom) {
        List<JsonObject> fromMain = after(SAVE_RELOAD, "main");
        List<JsonObject> fromReload = after(SAVE_RELOAD, "reload");
        boolean sameTimeline = fromMain.equals(fromReload);
        boolean sameResult = ItemStack.matches(mainBloom, reloadBloom);
        boolean cleanRoundTrip = roundTrip.equals(ROUND_TRIP_OK);
        String detail = "saved at tick %d; %s; %d events after the save %s; result %s".formatted(
                SAVE_RELOAD, roundTrip, fromMain.size(),
                sameTimeline ? "match" : "differ, " + firstDifference(fromMain, fromReload),
                sameResult ? "matches" : "differs: " + describe(reloadBloom));
        return new Rule("save_reload_equivalence", sameTimeline && sameResult && cleanRoundTrip, detail);
    }

    private static String firstDifference(List<JsonObject> main, List<JsonObject> reload) {
        for (int i = 0; i < Math.max(main.size(), reload.size()); i++) {
            JsonObject a = i < main.size() ? main.get(i) : null;
            JsonObject b = i < reload.size() ? reload.get(i) : null;
            if (!Objects.equals(a, b)) return "first at event " + i + ": main " + a + " vs reload " + b;
        }
        return "none";
    }

    /** Machine events after a tick, without the machine name, for comparing two machines. */
    private List<JsonObject> after(int tick, String machine) {
        List<JsonObject> events = new ArrayList<>();
        for (JsonObject event : recorder.events()) {
            if (event.get("tick").getAsInt() <= tick || !event.get("machine").getAsString().equals(machine)) continue;
            JsonObject copy = event.deepCopy();
            copy.remove("machine");
            events.add(copy);
        }
        return events;
    }

    private String summary(int readyTick, ItemStack bloom, List<Rule> rules) {
        StringBuilder out = new StringBuilder();
        out.append("# Lab run: ").append(NAME).append("\n\n");
        out.append("A survival player loads raw malachite into a bloomery, fires it with charcoal, pumps the bellows once ")
                .append("and collects the bloom. At tick ").append(SAVE_RELOAD)
                .append(" the bloomery is saved and loaded into a second one, which must finish the same way.\n\n");
        out.append("## Key moments (main bloomery)\n\n| Tick | Event |\n|---:|---|\n");
        for (JsonObject event : recorder.events()) {
            if (!event.get("machine").getAsString().equals("main") || event.get("type").getAsString().equals("block_entity")) continue;
            out.append("| ").append(event.get("tick").getAsInt()).append(" | ").append(describe(event)).append(" |\n");
        }
        out.append("\n## Final outputs\n\n");
        out.append("- Collected: ").append(describe(bloom)).append("\n");
        out.append("- Ready at tick ").append(readyTick).append(" (fired at ").append(FIRE)
                .append(", expected ").append(EXPECTED_READY).append(" ± ").append(READY_SLACK).append(")\n");
        out.append("- Timeline: ").append(recorder.events().size()).append(" events, schema v").append(Recorder.SCHEMA_VERSION).append("\n");
        out.append("\n## Rules\n\n");
        rules.forEach(rule -> out.append("- ").append(rule).append("\n"));
        return out.toString();
    }

    private static String describe(JsonObject event) {
        return switch (event.get("type").getAsString()) {
            case "action" -> "Player: " + event.get("action").getAsString();
            case "block_state" -> "Block state: lit=" + event.get("lit") + ", ready=" + event.get("ready");
            case "sound" -> "Sound `" + event.get("sound").getAsString() + "` at " + event.get("pos");
            case "particles" -> "Particles `" + event.get("particle").getAsString() + "` ×" + event.get("count") + " at " + event.get("pos");
            case "overlay" -> "Overlay `" + event.get("key").getAsString() + "`: \"" + event.get("text").getAsString() + "\"";
            default -> event.toString();
        };
    }

    private static String describe(ItemStack stack) {
        if (stack.isEmpty()) return "nothing";
        Float purity = stack.get(ModDataComponents.PURITY.get());
        String id = BuiltInRegistries.ITEM.getKey(stack.getItem()).toString();
        return purity == null ? id
                : String.format(Locale.ROOT, "%s, purity %.2f (grade %s)", id, purity, MaterialGrade.fromPurity(purity));
    }

    private CopperFurnaceEntity entity(BlockPos pos) {
        if (level.getBlockEntity(pos) instanceof CopperFurnaceEntity entity) return entity;
        throw helper.assertionException(helper.relativePos(pos), "test.error.expected_block_entity", pos);
    }

    /** Places a bloomery the way a player would, so the shaft extension goes on top. */
    private void placeBloomery(BlockPos relative) {
        BlockState state = ImperfectMaterials.BLOOMERY.get().defaultBlockState();
        helper.setBlock(relative, state);
        state.getBlock().setPlacedBy(level, helper.absolutePos(relative), state, player,
                new ItemStack(ImperfectMaterials.BLOOMERY_ITEM.get()));
    }

    /** A survival player with a real (embedded) connection, so overlay and inventory packets have somewhere to go. */
    private ServerPlayer labPlayer(String name) {
        GameProfile profile = new GameProfile(UUID.nameUUIDFromBytes(name.getBytes(StandardCharsets.UTF_8)), name);
        CommonListenerCookie cookie = CommonListenerCookie.createInitial(profile, false);
        ServerPlayer labPlayer = new ServerPlayer(level.getServer(), level, profile, cookie.clientInformation());
        Connection connection = new Connection(PacketFlow.SERVERBOUND);
        new EmbeddedChannel(connection);
        level.getServer().getPlayerList().placeNewPlayer(connection, labPlayer, cookie);
        labPlayer.setGameMode(GameType.SURVIVAL);
        return labPlayer;
    }

    private record Rule(String name, boolean passed, String detail) {
        @Override
        public String toString() {
            return "%s: %s (%s)".formatted(name, passed ? "PASS" : "FAIL", detail);
        }
    }
}
