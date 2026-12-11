package me.swpie.impat.lab.selftest;

import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.slf4j.Logger;

/** The crate's one slot and a use counter that is part of its client data. */
final class PlantedCrateEntity extends BlockEntity implements Container {
    private static final Logger LOGGER = LogUtils.getLogger();
    private ItemStack item = ItemStack.EMPTY;
    private int uses;

    PlantedCrateEntity(BlockPos pos, BlockState state) {
        super(PlantedBugs.CRATE.get(), pos, state);
    }

    private PlantedBugs.Bug bug() {
        return getBlockState().getBlock() instanceof PlantedCrateBlock block ? block.bug : PlantedBugs.Bug.CORRECT;
    }

    boolean insert(ItemStack held, Player player) {
        if (held.isEmpty() || !item.isEmpty()) return false;
        item = held.copyWithCount(1);
        held.consume(1, player);
        changed();
        return true;
    }

    void poke(Player player) {
        switch (bug()) {
            case FREE_ITEM -> player.getInventory().add(new ItemStack(Items.DIAMOND));
            case LOGS_ERROR -> LOGGER.error("Planted self-test error from the error_log_crate at {}", worldPosition);
            case CRASH -> throw new IllegalStateException("planted crash in crash_crate");
            default -> {
            }
        }
        uses++;
        // Planted: the no_sync crate changes its client data without sending it.
        if (bug() == PlantedBugs.Bug.NO_SYNC) setChanged();
        else changed();
    }

    private void changed() {
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), Block.UPDATE_CLIENTS);
    }

    @Override
    protected void saveAdditional(ValueOutput data) {
        super.saveAdditional(data);
        // Planted: the dupe_on_save crate writes twice what it holds.
        ItemStack saved = bug() == PlantedBugs.Bug.DUPE_ON_SAVE && !item.isEmpty() ? item.copyWithCount(item.getCount() * 2) : item;
        data.store("item", ItemStack.OPTIONAL_CODEC, saved);
        data.putInt("uses", uses);
    }

    @Override
    protected void loadAdditional(ValueInput data) {
        super.loadAdditional(data);
        item = data.read("item", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        uses = data.getIntOr("uses", 0);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        var tag = new CompoundTag();
        tag.putInt("uses", uses);
        return tag;
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        ItemStack held = item.copy();
        // Vanilla drops a Container block entity's contents here.
        super.preRemoveSideEffects(pos, state);
        // Planted: the double_drop crate drops its contents a second time.
        if (bug() == PlantedBugs.Bug.DOUBLE_DROP && level instanceof ServerLevel server) Block.popResource(server, pos, held);
    }

    @Override
    public void onChunkUnloaded() {
        super.onChunkUnloaded();
        // Planted: the unload_drop crate drops a copy of its contents when its chunk unloads.
        if (bug() == PlantedBugs.Bug.UNLOAD_DROP && level instanceof ServerLevel server) {
            Block.popResource(server, worldPosition, item.copy());
        }
    }

    @Override
    public int getContainerSize() {
        return 1;
    }

    @Override
    public boolean isEmpty() {
        return item.isEmpty();
    }

    @Override
    public ItemStack getItem(int slot) {
        return slot == 0 ? item : ItemStack.EMPTY;
    }

    @Override
    public ItemStack removeItem(int slot, int count) {
        if (slot != 0 || item.isEmpty() || count <= 0) return ItemStack.EMPTY;
        // Planted: the leaky crate hands items out without removing them.
        if (bug() == PlantedBugs.Bug.LEAKY) return item.copyWithCount(Math.min(count, item.getCount()));
        ItemStack taken = item.split(count);
        changed();
        return taken;
    }

    @Override
    public ItemStack removeItemNoUpdate(int slot) {
        ItemStack taken = item;
        item = ItemStack.EMPTY;
        return slot == 0 ? taken : ItemStack.EMPTY;
    }

    @Override
    public void setItem(int slot, ItemStack stack) {
        if (slot != 0) return;
        // Planted: the hungry crate voids what is put in through its container interface.
        item = bug() == PlantedBugs.Bug.HUNGRY ? ItemStack.EMPTY : stack;
        changed();
    }

    @Override
    public boolean stillValid(Player player) {
        return true;
    }

    @Override
    public void clearContent() {
        item = ItemStack.EMPTY;
    }
}
