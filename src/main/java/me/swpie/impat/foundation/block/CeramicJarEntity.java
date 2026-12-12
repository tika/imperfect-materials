package me.swpie.impat.foundation.block;

import me.swpie.impat.ImperfectMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Stores up to 16 units of workshop reagents/fluids (Raw Latex, Sulfuric Acid, Gases, Tar Pitch). */
public final class CeramicJarEntity extends BlockEntity {
    public static final int CAPACITY = 16;
    private ItemStack stored = ItemStack.EMPTY;

    public CeramicJarEntity(BlockPos pos, BlockState state) {
        super(ImperfectMaterials.CERAMIC_JAR_ENTITY.get(), pos, state);
    }

    private static boolean isStorable(ItemStack stack) {
        return stack.is(ImperfectMaterials.RAW_LATEX.get())
                || stack.is(ImperfectMaterials.SULFURIC_ACID.get())
                || stack.is(ImperfectMaterials.SO2_BOTTLE.get())
                || stack.is(ImperfectMaterials.HYDROGEN_BOTTLE.get())
                || stack.is(ImperfectMaterials.TAR_PITCH.get())
                || stack.is(ImperfectMaterials.SULFUR.get())
                || stack.is(ImperfectMaterials.BONE_ASH.get())
                || stack.is(ImperfectMaterials.QUICKLIME.get());
    }

    boolean insert(ServerPlayer player, ItemStack held, BlockState state) {
        if (!(level instanceof ServerLevel server) || !isStorable(held)) return false;
        if (!stored.isEmpty() && !ItemStack.isSameItemSameComponents(stored, held)) {
            player.sendOverlayMessage(Component.translatable("machine.impmat.ceramic_jar.mismatch", stored.getHoverName()));
            return true;
        }
        if (stored.getCount() >= CAPACITY) {
            player.sendOverlayMessage(Component.translatable("machine.impmat.ceramic_jar.full", stored.getHoverName(), CAPACITY));
            return true;
        }
        int room = CAPACITY - stored.getCount();
        int toTake = player.isShiftKeyDown() ? Math.min(room, held.getCount()) : 1;
        if (stored.isEmpty()) {
            stored = held.copyWithCount(toTake);
        } else {
            stored.grow(toTake);
        }
        held.consume(toTake, player);
        setChanged();
        syncState(server, worldPosition, state);
        server.playSound(null, worldPosition, ImperfectMaterials.JAR_POUR.get(), SoundSource.BLOCKS, 0.75F, 1.0F);
        player.sendOverlayMessage(Component.translatable("machine.impmat.ceramic_jar.status",
                stored.getHoverName(), stored.getCount(), CAPACITY));
        return true;
    }

    void extractOrInspect(ServerPlayer player, BlockState state) {
        if (!(level instanceof ServerLevel server)) return;
        if (stored.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("machine.impmat.ceramic_jar.empty"));
            return;
        }
        int take = player.isShiftKeyDown() ? stored.getCount() : 1;
        ItemStack out = stored.copyWithCount(take);
        stored.shrink(take);
        if (stored.isEmpty()) stored = ItemStack.EMPTY;
        player.getInventory().placeItemBackInInventory(out, false);
        setChanged();
        syncState(server, worldPosition, state);
        server.playSound(null, worldPosition, ImperfectMaterials.JAR_POUR.get(), SoundSource.BLOCKS, 0.7F, 1.15F);
    }

    private void syncState(ServerLevel server, BlockPos pos, BlockState state) {
        boolean filled = !stored.isEmpty();
        if (state.getValue(CeramicJarBlock.FILLED) != filled) {
            server.setBlock(pos, state.setValue(CeramicJarBlock.FILLED, filled), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !stored.isEmpty()) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), stored);
        }
        stored = ItemStack.EMPTY;
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        if (!stored.isEmpty()) out.store("stored", ItemStack.CODEC, stored);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        stored = in.read("stored", ItemStack.CODEC).orElse(ItemStack.EMPTY);
    }
}
