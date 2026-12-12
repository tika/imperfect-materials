package me.swpie.impat.foundation.block;

import me.swpie.impat.ImperfectMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/** Server-side casting basin: solidifies Bronze, Brass, or Silver into cast Pickaxe Heads in 40 ticks. */
public final class CastingBasinEntity extends BlockEntity {
    private static final int COOL_TICKS = 40;

    private ItemStack result = ItemStack.EMPTY;
    private int coolingRemaining;

    public CastingBasinEntity(BlockPos pos, BlockState state) {
        super(ImperfectMaterials.CASTING_BASIN_ENTITY.get(), pos, state);
    }

    private static ItemStack headFor(ItemStack metal) {
        if (metal.is(ImperfectMaterials.BRONZE_INGOT.get())) return new ItemStack(ImperfectMaterials.BRONZE_PICKAXE_HEAD.get());
        if (metal.is(ImperfectMaterials.BRASS_INGOT.get())) return new ItemStack(ImperfectMaterials.BRASS_PICKAXE_HEAD.get());
        if (metal.is(ImperfectMaterials.SILVER_INGOT.get())) return new ItemStack(ImperfectMaterials.SILVER_PICKAXE_HEAD.get());
        return ItemStack.EMPTY;
    }

    boolean useItem(ServerPlayer player, ItemStack held, BlockState state) {
        if (!(level instanceof ServerLevel server) || !result.isEmpty()) return false;
        ItemStack cast = headFor(held);
        if (cast.isEmpty()) return false;
        if (held.getCount() < 2) {
            player.sendOverlayMessage(Component.translatable("machine.impmat.casting_basin.need_two"));
            return true;
        }
        held.consume(2, player);
        result = cast;
        coolingRemaining = COOL_TICKS;
        setChanged();
        syncState(server, worldPosition, state);
        server.playSound(null, worldPosition, ImperfectMaterials.CRUCIBLE_MELT.get(), SoundSource.BLOCKS, 0.75F, 1.15F);
        server.sendParticles(ParticleTypes.LAVA, worldPosition.getX() + 0.5, worldPosition.getY() + 0.45, worldPosition.getZ() + 0.5,
                4, 0.16, 0.05, 0.16, 0.02);
        player.sendOverlayMessage(Component.translatable("machine.impmat.casting_basin.poured", cast.getHoverName()));
        return true;
    }

    void interact(ServerPlayer player, BlockState state) {
        if (!(level instanceof ServerLevel server)) return;
        if (result.isEmpty()) {
            player.sendOverlayMessage(Component.translatable("machine.impmat.casting_basin.empty"));
            return;
        }
        if (coolingRemaining > 0) {
            player.sendOverlayMessage(Component.translatable("machine.impmat.casting_basin.cooling"));
            return;
        }
        player.getInventory().placeItemBackInInventory(result, false);
        result = ItemStack.EMPTY;
        setChanged();
        syncState(server, worldPosition, state);
        server.playSound(null, worldPosition, SoundEvents.ITEM_PICKUP, SoundSource.BLOCKS, 0.75F, 1.05F);
    }

    void tick(ServerLevel level, BlockPos pos, BlockState state) {
        if (coolingRemaining > 0) {
            coolingRemaining--;
            if (coolingRemaining == 0) {
                level.playSound(null, pos, ImperfectMaterials.QUENCH_SIZZLE.get(), SoundSource.BLOCKS, 0.65F, 1.25F);
                level.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        5, 0.15, 0.08, 0.15, 0.02);
                setChanged();
                syncState(level, pos, state);
            } else if ((coolingRemaining & 7) == 0) {
                setChanged();
            }
        }
    }

    private int visualStage() {
        if (result.isEmpty()) return 0;
        return coolingRemaining > 0 ? 1 : 2;
    }

    private void syncState(ServerLevel server, BlockPos pos, BlockState state) {
        int st = visualStage();
        if (state.getValue(CastingBasinBlock.STAGE) != st) {
            server.setBlock(pos, state.setValue(CastingBasinBlock.STAGE, st), Block.UPDATE_CLIENTS);
        }
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        if (level != null && !result.isEmpty()) {
            Containers.dropItemStack(level, pos.getX(), pos.getY(), pos.getZ(), result);
        }
        result = ItemStack.EMPTY;
        coolingRemaining = 0;
        super.preRemoveSideEffects(pos, state);
    }

    @Override
    protected void saveAdditional(ValueOutput out) {
        super.saveAdditional(out);
        out.putInt("cooling", coolingRemaining);
        if (!result.isEmpty()) out.store("result", ItemStack.CODEC, result);
    }

    @Override
    protected void loadAdditional(ValueInput in) {
        super.loadAdditional(in);
        coolingRemaining = Math.max(0, in.getIntOr("cooling", 0));
        result = in.read("result", ItemStack.CODEC).orElse(ItemStack.EMPTY);
    }
}
