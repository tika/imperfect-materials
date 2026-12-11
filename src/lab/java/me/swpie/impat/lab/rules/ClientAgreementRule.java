package me.swpie.impat.lab.rules;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.NbtOps;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * The main player's client, rebuilt from the packets the server sent it (see {@link ClientView}), agrees with
 * the server about every block and block entity in the test area, every item entity seen there and the
 * player's inventory. Packets go out one tick after a change, so at the end of each tick the client must
 * match the server either now or at the end of the previous tick.
 */
public final class ClientAgreementRule implements LabRule {
    public static final String NAME = "client_agreement";
    /** Block entity types whose client copy is simulated rather than synced. */
    private static final Set<Identifier> SIMULATED = Set.of(Identifier.withDefaultNamespace("piston"));
    private static final String UNKNOWN = "(chunk not received)";

    private final Set<Integer> seenItems = new HashSet<>();
    private final Set<String> checkedKeys = new HashSet<>();
    private Map<String, String> previous;
    /**
     * Divergences seen at the end of the last tick, by key, with their report text. Two interactions in one tick can
     * leave the client holding the state between them (the server sends it mid-tick and corrects it next tick, as it
     * does for a real player), so a divergence fails the rule only if it is still there one tick later.
     */
    private Map<String, String> pending = Map.of();
    private String failure;
    private int checks;

    @Override
    public String name() {
        return NAME;
    }

    @Override
    public void endOfTick(RunContext run) {
        ClientView view = run.clientView();
        if (view == null || failure != null) return;
        Map<String, String> server = server(run);
        Map<String, String> client = client(run, view);
        if (previous == null) {
            // The run set its fixture up this tick; the packets for it go out next tick.
            previous = server;
            return;
        }
        var keys = new LinkedHashSet<String>(server.keySet());
        keys.addAll(previous.keySet());
        keys.addAll(client.keySet());
        checks++;
        var diverged = new java.util.LinkedHashMap<String, String>();
        for (String key : keys) {
            String seen = client.get(key);
            if (UNKNOWN.equals(seen)) continue;
            checkedKeys.add(key);
            if (Objects.equals(seen, server.get(key)) || Objects.equals(seen, previous.get(key))) continue;
            String report = "first divergence at tick %d, %s: client has %s, server has %s".formatted(
                    run.now(), key, seen == null ? "nothing" : seen, server.get(key) == null ? "nothing" : server.get(key));
            if (pending.containsKey(key)) {
                failure = pending.get(key) + " (still diverged at tick " + run.now() + ")";
                return;
            }
            diverged.put(key, report);
        }
        pending = diverged;
        previous = server;
    }

    private Map<String, String> server(RunContext run) {
        var level = run.level();
        var result = new LinkedHashMap<String, String>();
        for (BlockPos pos : run.clientView().watched()) {
            BlockState state = level.getBlockState(pos);
            result.put(blockKey(run, pos), state.toString());
            BlockEntity entity = state.hasBlockEntity() ? level.getBlockEntity(pos) : null;
            if (entity != null && !SIMULATED.contains(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(entity.getType()))) {
                result.put(entityKey(run, pos), entity.getUpdateTag(level.registryAccess()).toString());
            }
        }
        for (ItemEntity item : run.helper().getEntities(EntityTypes.ITEM)) seenItems.add(item.getId());
        for (int id : seenItems) {
            if (level.getEntity(id) instanceof ItemEntity item && !item.isRemoved()) {
                result.put(itemKey(id), stack(run, item.getItem()));
            }
        }
        var inventory = run.clientView().player().getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            result.put(slotKey(slot), stack(run, inventory.getItem(slot)));
        }
        return result;
    }

    private Map<String, String> client(RunContext run, ClientView view) {
        var result = new LinkedHashMap<String, String>();
        for (BlockPos pos : view.watched()) {
            BlockState state = view.block(pos);
            if (state == null) {
                result.put(blockKey(run, pos), UNKNOWN);
                result.put(entityKey(run, pos), UNKNOWN);
                continue;
            }
            result.put(blockKey(run, pos), state.toString());
            var tag = view.blockEntity(pos);
            if (tag != null && run.level().getBlockEntity(pos) instanceof BlockEntity entity
                    && SIMULATED.contains(BuiltInRegistries.BLOCK_ENTITY_TYPE.getKey(entity.getType()))) continue;
            if (tag != null) result.put(entityKey(run, pos), tag.toString());
        }
        view.items().forEach((id, stack) -> {
            if (seenItems.contains(id)) result.put(itemKey(id), stack(run, stack));
        });
        var inventory = view.player().getInventory();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            result.put(slotKey(slot), view.inventoryKnown() ? stack(run, view.inventory(slot)) : UNKNOWN);
        }
        return result;
    }

    private static String blockKey(RunContext run, BlockPos pos) {
        return "block " + relative(run, pos);
    }

    private static String entityKey(RunContext run, BlockPos pos) {
        return "block entity " + relative(run, pos);
    }

    private static String itemKey(int id) {
        return "item entity #" + id;
    }

    private static String slotKey(int slot) {
        return "inventory slot " + slot;
    }

    private static String relative(RunContext run, BlockPos pos) {
        BlockPos origin = run.absolute(BlockPos.ZERO);
        return "[" + pos.subtract(origin).toShortString() + "]";
    }

    private static String stack(RunContext run, ItemStack stack) {
        if (stack.isEmpty()) return "empty";
        return ItemStack.CODEC.encodeStart(run.level().registryAccess().createSerializationContext(NbtOps.INSTANCE), stack)
                .mapOrElse(Object::toString, error -> stack.getCount() + " × " + Items.id(stack));
    }

    @Override
    public RuleResult evaluate(RunContext run) {
        if (run.clientView() == null) return new RuleResult(NAME, true, "no client view for this run");
        if (failure != null) return new RuleResult(NAME, false, failure);
        if (checks == 0) return new RuleResult(NAME, true, "the run ended before the first comparison");
        long unknown = run.clientView().watched().stream().filter(pos -> run.clientView().block(pos) == null).count();
        if (unknown > 0) {
            return new RuleResult(NAME, false, "the client never received the chunk for " + unknown + " of "
                    + run.clientView().watched().size() + " blocks in the test area");
        }
        long blocks = checkedKeys.stream().filter(key -> key.startsWith("block [")).count();
        long entities = checkedKeys.stream().filter(key -> key.startsWith("block entity")).count();
        long items = checkedKeys.stream().filter(key -> key.startsWith("item entity")).count();
        long slots = checkedKeys.stream().filter(key -> key.startsWith("inventory")).count();
        return new RuleResult(NAME, true, "client view matches the server at the end of %d ticks: %d blocks, %d block %s, %d item %s, %d inventory slots"
                .formatted(checks, blocks, entities, entities == 1 ? "entity" : "entities", items,
                        items == 1 ? "entity" : "entities", slots));
    }
}
