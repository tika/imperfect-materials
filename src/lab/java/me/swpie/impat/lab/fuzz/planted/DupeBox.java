package me.swpie.impat.lab.fuzz.planted;

import com.mojang.serialization.MapCodec;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.registries.RegisterEvent;

/**
 * A deliberately broken block for the fuzzer's self-test. It exists only in the lab source set and is registered
 * only in fuzz runs ({@code -Dlab.fuzz=true}); it never reaches the mod jar.
 *
 * <p>Use it with an item to put one in; sneak-use to take everything back; break it and it drops what it holds.
 * <b>The planted bug:</b> a box that was loaded from saved data drops its contents twice when broken. Only a
 * save and reload followed by a break shows it, which the always-on save/reload rule catches.
 */
@EventBusSubscriber(modid = "impmat_lab")
public final class DupeBox {
    public static final Identifier ID = Identifier.fromNamespaceAndPath("impmat_lab", "dupe_box");
    private static Block block;
    private static BlockEntityType<Entity> type;

    private DupeBox() {
    }

    public static boolean enabled() {
        return Boolean.getBoolean("lab.fuzz");
    }

    @SubscribeEvent
    static void register(RegisterEvent event) {
        if (!enabled()) return;
        event.register(Registries.BLOCK, ID, () -> block = new BoxBlock(BlockBehaviour.Properties.of()
                .strength(1.0F).setId(ResourceKey.create(Registries.BLOCK, ID))));
        event.register(Registries.BLOCK_ENTITY_TYPE, ID, () -> type = new BlockEntityType<>(Entity::new, block));
    }

    static final class BoxBlock extends BaseEntityBlock {
        static final MapCodec<BoxBlock> CODEC = simpleCodec(BoxBlock::new);
        @Override protected MapCodec<BoxBlock> codec() { return CODEC; }
        BoxBlock(Properties properties) {
            super(properties);
        }

        @Override
        public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
            return new Entity(pos, state);
        }

        @Override
        protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                              InteractionHand hand, BlockHitResult hit) {
            if (!(level.getBlockEntity(pos) instanceof Entity box)) return InteractionResult.PASS;
            if (player.isShiftKeyDown()) {
                if (!box.stored.isEmpty()) {
                    player.getInventory().placeItemBackInInventory(box.stored);
                    box.stored = ItemStack.EMPTY;
                    box.setChanged();
                }
                return InteractionResult.SUCCESS;
            }
            if (stack.isEmpty()) return InteractionResult.TRY_WITH_EMPTY_HAND;
            if (box.stored.isEmpty() || ItemStack.isSameItemSameComponents(box.stored, stack)
                    && box.stored.getCount() < box.stored.getMaxStackSize()) {
                if (box.stored.isEmpty()) {
                    box.stored = stack.copyWithCount(1);
                } else {
                    box.stored.grow(1);
                }
                stack.consume(1, player);
                box.setChanged();
            }
            return InteractionResult.SUCCESS;
        }
    }

    static final class Entity extends BlockEntity {
        private ItemStack stored = ItemStack.EMPTY;
        private boolean loaded;

        Entity(BlockPos pos, BlockState state) {
            super(type, pos, state);
        }

        @Override
        protected void saveAdditional(ValueOutput data) {
            super.saveAdditional(data);
            data.store("stored", ItemStack.OPTIONAL_CODEC, stored);
        }

        @Override
        protected void loadAdditional(ValueInput data) {
            super.loadAdditional(data);
            stored = data.read("stored", ItemStack.OPTIONAL_CODEC).orElse(ItemStack.EMPTY);
            loaded = true;
        }

        @Override
        public void preRemoveSideEffects(BlockPos pos, BlockState state) {
            super.preRemoveSideEffects(pos, state);
            if (level instanceof ServerLevel server) {
                // PLANTED BUG: a box loaded from saved data drops its contents twice.
                if (loaded) Block.popResource(server, pos, stored.copy());
                Block.popResource(server, pos, stored);
                stored = ItemStack.EMPTY;
            }
        }
    }
}
