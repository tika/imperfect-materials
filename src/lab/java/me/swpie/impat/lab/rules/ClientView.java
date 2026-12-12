package me.swpie.impat.lab.rules;

import me.swpie.impat.lab.LabEffects;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundBlockUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundChunkBatchFinishedPacket;
import net.minecraft.network.protocol.game.ClientboundContainerClosePacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetContentPacket;
import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.network.protocol.game.ClientboundForgetLevelChunkPacket;
import net.minecraft.network.protocol.game.ClientboundLevelChunkWithLightPacket;
import net.minecraft.network.protocol.game.ClientboundOpenScreenPacket;
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket;
import net.minecraft.network.protocol.game.ClientboundSectionBlocksUpdatePacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundSetPlayerInventoryPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What one player's client would know about a region, rebuilt only from the clientbound packets the server
 * sends it: chunk data, block and block entity updates, item entity spawns and data, and inventory contents.
 * No client classes are involved. Use it on the server thread.
 */
public final class ClientView implements AutoCloseable {
    private final ServerLevel level;
    private final ServerPlayer player;
    private final Set<BlockPos> watched;
    private final Map<BlockPos, BlockState> blocks = new HashMap<>();
    /** Present for every known position whose client block has a block entity; empty until data arrives. */
    private final Map<BlockPos, CompoundTag> blockEntities = new HashMap<>();
    private final Map<Integer, ItemStack> items = new HashMap<>();
    private final Map<Integer, ItemStack> inventory = new HashMap<>();
    private AbstractContainerMenu openMenu;
    private boolean inventoryKnown;
    private int packets;
    private Runnable detach = () -> {};

    public ClientView(ServerLevel level, ServerPlayer player, Collection<BlockPos> watched) {
        this.level = level;
        this.player = player;
        this.watched = Set.copyOf(watched);
    }

    /** Start listening. Call before the player joins so the initial chunk and inventory packets are seen. */
    public ClientView attach() {
        detach = LabEffects.observePackets(player, this::accept);
        return this;
    }

    @Override
    public void close() {
        detach.run();
    }

    public ServerPlayer player() {
        return player;
    }

    public Set<BlockPos> watched() {
        return watched;
    }

    /** The block the client has at a watched position, or null if its chunk has not arrived. */
    public BlockState block(BlockPos pos) {
        return blocks.get(pos);
    }

    /** The block entity data the client has received, or null if the client has no block entity there. */
    public CompoundTag blockEntity(BlockPos pos) {
        return blockEntities.get(pos);
    }

    /** Item entities the client has been told about, by network id. */
    public Map<Integer, ItemStack> items() {
        return items;
    }

    public boolean inventoryKnown() {
        return inventoryKnown;
    }

    /** The client's copy of a player inventory slot. */
    public ItemStack inventory(int slot) {
        return inventory.getOrDefault(slot, ItemStack.EMPTY);
    }

    public int packets() {
        return packets;
    }

    private void accept(Packet<?> packet) {
        packets++;
        switch (packet) {
            case ClientboundLevelChunkWithLightPacket chunk -> chunk(chunk);
            // A real client acknowledges each chunk batch; without that the server sends one batch and stops.
            case ClientboundChunkBatchFinishedPacket ignored -> player.connection.chunkSender.onChunkBatchReceivedByClient(64.0F);
            case ClientboundForgetLevelChunkPacket forget -> forget(forget.pos());
            case ClientboundBlockUpdatePacket update -> setBlock(update.getPos(), update.getBlockState());
            case ClientboundSectionBlocksUpdatePacket section -> section.runUpdates(this::setBlock);
            case ClientboundBlockEntityDataPacket data -> {
                BlockPos pos = data.getPos().immutable();
                // As on the client: data for a block entity it does not have is dropped; empty data changes nothing.
                if (blockEntities.containsKey(pos) && !data.getTag().isEmpty()) blockEntities.put(pos, data.getTag().copy());
            }
            case ClientboundAddEntityPacket add -> {
                if (add.getType() == EntityType.ITEM) items.put(add.getId(), ItemStack.EMPTY);
            }
            case ClientboundSetEntityDataPacket data -> {
                if (!items.containsKey(data.id())) break;
                for (var value : data.packedItems()) {
                    if (value.value() instanceof ItemStack stack) items.put(data.id(), stack.copy());
                }
            }
            case ClientboundRemoveEntitiesPacket remove -> remove.getEntityIds().forEach(items::remove);
            case ClientboundOpenScreenPacket open -> openMenu = open.getType().create(open.getContainerId(), player.getInventory());
            case ClientboundContainerClosePacket close -> {
                if (openMenu != null && close.getContainerId() == openMenu.containerId) openMenu = null;
            }
            case ClientboundContainerSetContentPacket content -> {
                AbstractContainerMenu menu = menuFor(content.containerId());
                if (menu == null) break;
                for (int slot = 0; slot < content.items().size(); slot++) menuSlot(menu, slot, content.items().get(slot));
                if (menu == player.inventoryMenu) inventoryKnown = true;
            }
            case ClientboundContainerSetSlotPacket slot -> {
                AbstractContainerMenu menu = menuFor(slot.getContainerId());
                if (menu != null) menuSlot(menu, slot.getSlot(), slot.getItem());
            }
            case ClientboundSetPlayerInventoryPacket slot -> inventory.put(slot.slot(), slot.contents().copy());
            default -> {
            }
        }
    }

    private AbstractContainerMenu menuFor(int containerId) {
        if (containerId == player.inventoryMenu.containerId) return player.inventoryMenu;
        if (openMenu != null && containerId == openMenu.containerId) return openMenu;
        return null;
    }

    private void menuSlot(AbstractContainerMenu menu, int menuSlot, ItemStack stack) {
        if (menuSlot < 0 || menuSlot >= menu.slots.size()) return;
        var slot = menu.getSlot(menuSlot);
        if (slot.container == player.getInventory()) inventory.put(slot.getContainerSlot(), stack.copy());
    }

    private void chunk(ClientboundLevelChunkWithLightPacket packet) {
        int chunkX = packet.getX();
        int chunkZ = packet.getZ();
        List<BlockPos> inChunk = watched.stream()
                .filter(pos -> SectionPos.blockToSectionCoord(pos.getX()) == chunkX
                        && SectionPos.blockToSectionCoord(pos.getZ()) == chunkZ).toList();
        if (inChunk.isEmpty()) return;
        FriendlyByteBuf buffer = packet.getChunkData().getReadBuffer();
        var sections = new LevelChunkSection[level.getSectionsCount()];
        for (int index = 0; index < sections.length; index++) {
            sections[index] = new LevelChunkSection(level.palettedContainerFactory());
            sections[index].read(buffer);
        }
        for (BlockPos pos : inChunk) {
            var section = sections[level.getSectionIndex(pos.getY())];
            BlockState state = section.getBlockState(pos.getX() & 15, pos.getY() & 15, pos.getZ() & 15);
            blocks.put(pos, state);
            if (hasBlockEntity(pos, state)) blockEntities.put(pos, new CompoundTag());
            else blockEntities.remove(pos);
        }
        packet.getChunkData().getBlockEntitiesTagsConsumer(chunkX, chunkZ).accept((pos, type, tag) -> {
            BlockPos at = pos.immutable();
            if (blockEntities.containsKey(at) && tag != null) blockEntities.put(at, tag.copy());
        });
    }

    private void forget(ChunkPos chunk) {
        for (BlockPos pos : new HashSet<>(blocks.keySet())) {
            if (SectionPos.blockToSectionCoord(pos.getX()) == chunk.x() && SectionPos.blockToSectionCoord(pos.getZ()) == chunk.z()) {
                blocks.remove(pos);
                blockEntities.remove(pos);
            }
        }
    }

    private void setBlock(BlockPos at, BlockState state) {
        BlockPos pos = at.immutable();
        if (!watched.contains(pos) || !blocks.containsKey(pos)) return;
        BlockState previous = blocks.put(pos, state);
        // As LevelChunk.setBlockState on the client: a different block gets a fresh block entity.
        if (!hasBlockEntity(pos, state)) {
            blockEntities.remove(pos);
        } else if (!previous.is(state.getBlock()) || !blockEntities.containsKey(pos)) {
            blockEntities.put(pos, new CompoundTag());
        }
    }

    /** Whether the client would create a block entity for this state, as some blocks only do for some states. */
    private static boolean hasBlockEntity(BlockPos pos, BlockState state) {
        return state.hasBlockEntity() && state.getBlock() instanceof EntityBlock block && block.newBlockEntity(pos, state) != null;
    }
}
