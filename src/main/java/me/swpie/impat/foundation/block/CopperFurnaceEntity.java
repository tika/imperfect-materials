package me.swpie.impat.foundation.block;

import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.foundation.ModDataComponents;
import me.swpie.impat.sim.Feed;
import me.swpie.impat.sim.Furnace;
import me.swpie.impat.sim.Product;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import org.jspecify.annotations.Nullable;

public final class CopperFurnaceEntity extends BlockEntity {
    private final Furnace furnace;
    /** The loaded item itself, kept so it saves and returns exactly as it went in. */
    private ItemStack charge = ItemStack.EMPTY;

    public CopperFurnaceEntity(BlockPos pos, BlockState state) {
        super(ImperfectMaterials.COPPER_FURNACE.get(), pos, state);
        furnace = new Furnace(kindOf(state));
    }

    /** Read-only view for tests; change state through the block instead. */
    public Furnace furnace() {
        return furnace;
    }

    static boolean accepts(ItemStack stack, BlockState state) {
        Feed feed = feedOf(stack);
        return feed != null && kindOf(state).accepts(feed);
    }

    static boolean isFuel(ItemStack stack, BlockState state) {
        return stack.is(Items.CHARCOAL) || (kindOf(state).burnsCoal() && stack.is(Items.COAL));
    }

    private static Furnace.Kind kindOf(BlockState state) {
        return CopperFurnaceBlock.isRoaster(state) ? Furnace.Kind.ROASTER : Furnace.Kind.BLOOMERY;
    }

    private static @Nullable Feed feedOf(ItemStack stack) {
        if (stack.is(ImperfectMaterials.ROASTED_COPPER_DUST.get())) return Feed.ROASTED_COPPER_DUST;
        if (stack.is(ImperfectMaterials.RAW_MALACHITE.get())) return Feed.MALACHITE;
        if (stack.is(ImperfectMaterials.RAW_NATIVE_COPPER.get())) return Feed.NATIVE_COPPER;
        if (stack.is(ImperfectMaterials.RAW_CHALCOPYRITE.get())) return Feed.CHALCOPYRITE;
        return null;
    }

    private static @Nullable Product productOf(ItemStack stack) {
        Float purity = stack.get(ModDataComponents.PURITY.get());
        if (stack.is(ImperfectMaterials.COPPER_BLOOM.get())) return new Product(Product.Kind.COPPER_BLOOM, purity);
        if (stack.is(ImperfectMaterials.ROASTED_COPPER_DUST.get())) return new Product(Product.Kind.ROASTED_COPPER_DUST, purity);
        return null;
    }

    private static ItemStack stackOf(@Nullable Product product) {
        if (product == null) return ItemStack.EMPTY;
        ItemStack stack = new ItemStack(product.kind() == Product.Kind.COPPER_BLOOM
                ? ImperfectMaterials.COPPER_BLOOM.get() : ImperfectMaterials.ROASTED_COPPER_DUST.get());
        if (product.purity() != null) {
            stack.set(ModDataComponents.PURITY.get(), product.purity());
        }
        return stack;
    }

    void loadOrFire(ServerPlayer player, ItemStack held, BlockState state) {
        if (!furnace.isIdle()) {
            showStatus(player, state);
        } else if (isFuel(held, state)) {
            if (!furnace.fire()) {
                showStatus(player, state);
                return;
            }
            held.consume(1, player);
            setChanged();
            if (level instanceof ServerLevel server) {
                server.setBlock(worldPosition, state.setValue(CopperFurnaceBlock.LIT, true), Block.UPDATE_ALL);
                server.playSound(null, worldPosition, SoundEvents.FLINTANDSTEEL_USE, SoundSource.BLOCKS, 0.7F, 0.85F);
            }
        } else if (furnace.load(feedOf(held), held.get(ModDataComponents.PURITY.get()))) {
            charge = held.copyWithCount(1);
            held.consume(1, player);
            setChanged();
            if (level instanceof ServerLevel server) {
                server.playSound(null, worldPosition, SoundEvents.DECORATED_POT_INSERT, SoundSource.BLOCKS, 0.7F, 0.85F);
            }
            showStatus(player, state);
        } else {
            showStatus(player, state);
        }
    }

    void inspectOrCollect(ServerPlayer player, BlockState state, boolean atBase) {
        if (furnace.output() != null && atBase) {
            boolean roaster = furnace.kind() == Furnace.Kind.ROASTER;
            player.getInventory().placeItemBackInInventory(stackOf(furnace.takeOutput()), false);
            if (roaster) {
                player.getInventory().placeItemBackInInventory(new ItemStack(ImperfectMaterials.SULFUR.get()), false);
            }
            setChanged();
            if (level instanceof ServerLevel server) {
                server.setBlock(worldPosition, state.setValue(CopperFurnaceBlock.READY, false), Block.UPDATE_CLIENTS);
            }
        } else if (atBase && player.isShiftKeyDown() && furnace.isFiring() && furnace.kind() == Furnace.Kind.BLOOMERY) {
            if (level instanceof ServerLevel server && furnace.bellows()) {
                setChanged();
                server.playSound(null, worldPosition, ImperfectMaterials.BLOOMERY_DRAFT.get(),
                         SoundSource.BLOCKS, 0.8F, 1.2F);
                server.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE, worldPosition.getX() + 0.5,
                        worldPosition.getY() + 2.04, worldPosition.getZ() + 0.5, 3, 0.1, 0.05, 0.1, 0.04);
            }
        } else if (player.isShiftKeyDown() && !furnace.isFiring() && !charge.isEmpty()) {
            furnace.unload();
            player.getInventory().placeItemBackInInventory(charge, false);
            charge = ItemStack.EMPTY;
            setChanged();
        } else {
            showStatus(player, state);
        }
    }

    private void showStatus(ServerPlayer player, BlockState state) {
        boolean roaster = CopperFurnaceBlock.isRoaster(state);
        Component message;
        if (furnace.output() != null) {
            message = Component.translatable("machine.impmat.ready", stackOf(furnace.output()).getHoverName());
        } else if (furnace.isFiring()) {
            message = Component.translatable(roaster ? "machine.impmat.roasting" : "machine.impmat.reducing",
                    furnace.progressPercent());
        } else if (furnace.charge() != null) {
            message = Component.translatable(roaster ? "machine.impmat.roaster_fuel" : "machine.impmat.bloomery_fuel");
        } else {
            message = Component.translatable(roaster ? "machine.impmat.roaster_feed" : "machine.impmat.bloomery_feed");
        }
        player.sendOverlayMessage(message);
    }

    void tick(ServerLevel server, BlockPos pos, BlockState state) {
        if (!furnace.isFiring()) {
            // Derive the visible output from the saved inventory, including worlds made before READY existed.
            boolean ready = furnace.output() != null;
            if (state.getValue(CopperFurnaceBlock.LIT) || state.getValue(CopperFurnaceBlock.READY) != ready) {
                server.setBlock(pos, state.setValue(CopperFurnaceBlock.LIT, false)
                        .setValue(CopperFurnaceBlock.READY, ready), Block.UPDATE_ALL);
            }
            return;
        }
        if (!((CopperFurnaceBlock) state.getBlock()).hasExtension(server, pos, state)) {
            return;
        }
        if (furnace.tick()) {
            charge = ItemStack.EMPTY;
            server.setBlock(pos, state.setValue(CopperFurnaceBlock.LIT, false)
                    .setValue(CopperFurnaceBlock.READY, true), Block.UPDATE_ALL);
            server.playSound(null, pos, ImperfectMaterials.BATCH_READY.get(), SoundSource.BLOCKS, 0.8F, 1.0F);
            server.sendParticles(ParticleTypes.POOF, pos.getX() + 0.5,
                    pos.getY() + (CopperFurnaceBlock.isRoaster(state) ? 1.03 : 2.03), pos.getZ() + 0.5,
                    6, 0.14, 0.10, 0.14, 0.025);
        }
        setChanged();
    }

    @Override
    protected void saveAdditional(ValueOutput data) {
        super.saveAdditional(data);
        data.store("charge", ItemStack.OPTIONAL_CODEC, charge);
        data.store("output", ItemStack.OPTIONAL_CODEC, stackOf(furnace.output()));
        data.putInt("remaining_ticks", furnace.remainingTicks());
        data.putInt("draft_ticks", furnace.draftTicks());
    }

    @Override
    protected void loadAdditional(ValueInput data) {
        super.loadAdditional(data);
        charge = data.read("charge", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        ItemStack output = data.read("output", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
        furnace.restore(feedOf(charge), charge.get(ModDataComponents.PURITY.get()), productOf(output),
                data.getIntOr("remaining_ticks", 0), data.getIntOr("draft_ticks", 0));
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (level instanceof ServerLevel server) {
            Block.popResource(server, pos, charge);
            Block.popResource(server, pos, stackOf(furnace.output()));
            charge = ItemStack.EMPTY;
            furnace.restore(null, null, null, 0, 0);
        }
    }
}
