package me.swpie.impat.foundation.block;

import me.swpie.impat.ImperfectMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Age 1 Workshop Quench & Panning Trough:
 * - Fill with a Water Bucket.
 * - Wash Gravel by gravity separation to pan out Raw Tin (Cassiterite).
 * - Rapidly quench-cool an adjacent hot Alloy Crucible (with steam cloud + sizzle) to switch
 *   from metal alloying (1085 C) down to rubber vulcanization (150-300 C).
 */
public final class QuenchTroughBlock extends Block {
    public static final BooleanProperty FILLED = BooleanProperty.create("filled");
    private static final VoxelShape SHAPE = Block.box(1, 0, 1, 15, 10, 15);

    public QuenchTroughBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(FILLED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FILLED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        boolean filled = state.getValue(FILLED);

        if (!filled && stack.is(Items.WATER_BUCKET)) {
            if (level instanceof ServerLevel server && player instanceof ServerPlayer sp) {
                level.setBlock(pos, state.setValue(FILLED, true), Block.UPDATE_ALL);
                if (!sp.isCreative()) {
                    stack.consume(1, sp);
                    sp.getInventory().placeItemBackInInventory(new ItemStack(Items.BUCKET), false);
                }
                server.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.85F, 1.0F);
                server.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.6, pos.getZ() + 0.5,
                        8, 0.25, 0.1, 0.25, 0.04);
            }
            return InteractionResult.SUCCESS;
        }

        if (filled && stack.is(Items.GRAVEL)) {
            if (level instanceof ServerLevel server && player instanceof ServerPlayer sp) {
                stack.consume(1, sp);
                sp.getInventory().placeItemBackInInventory(new ItemStack(ImperfectMaterials.RAW_TIN.get()), false);
                server.playSound(null, pos, SoundEvents.GENERIC_SPLASH, SoundSource.BLOCKS, 0.7F, 1.2F);
                server.sendParticles(ParticleTypes.SPLASH, pos.getX() + 0.5, pos.getY() + 0.65, pos.getZ() + 0.5,
                        10, 0.22, 0.12, 0.22, 0.05);
            }
            return InteractionResult.SUCCESS;
        }

        if (filled && stack.is(ImperfectMaterials.SO2_BOTTLE.get())) {
            if (level instanceof ServerLevel server && player instanceof ServerPlayer sp) {
                stack.consume(1, sp);
                sp.getInventory().placeItemBackInInventory(new ItemStack(ImperfectMaterials.SULFURIC_ACID.get()), false);
                server.playSound(null, pos, ImperfectMaterials.ACID_BUBBLE.get(), SoundSource.BLOCKS, 0.85F, 1.0F);
                server.sendParticles(ParticleTypes.BUBBLE_POP, pos.getX() + 0.5, pos.getY() + 0.65, pos.getZ() + 0.5,
                        12, 0.22, 0.15, 0.22, 0.04);
                sp.sendOverlayMessage(Component.translatable("machine.impmat.quench_trough.acid_made"));
            }
            return InteractionResult.SUCCESS;
        }

        if (filled && stack.is(ImperfectMaterials.COPPER_BLOOM.get())) {
            if (level instanceof ServerLevel server && player instanceof ServerPlayer sp) {
                server.playSound(null, pos, ImperfectMaterials.QUENCH_SIZZLE.get(), SoundSource.BLOCKS, 0.85F, 1.0F);
                server.sendParticles(ParticleTypes.CLOUD, pos.getX() + 0.5, pos.getY() + 0.75, pos.getZ() + 0.5,
                        10, 0.2, 0.2, 0.2, 0.04);
                sp.sendOverlayMessage(Component.translatable("machine.impmat.quench_trough.quenched"));
            }
            return InteractionResult.SUCCESS;
        }

        return InteractionResult.TRY_WITH_EMPTY_HAND;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server && player instanceof ServerPlayer sp) {
            if (!state.getValue(FILLED)) {
                sp.sendOverlayMessage(Component.translatable("machine.impmat.quench_trough.empty"));
                return InteractionResult.SUCCESS;
            }
            // Rapidly quench-cool any adjacent hot Alloy Crucible
            for (Direction dir : Direction.Plane.HORIZONTAL) {
                BlockPos adj = pos.relative(dir);
                if (server.getBlockEntity(adj) instanceof AlloyCrucibleEntity crucible && crucible.quenchCool(server)) {
                    server.playSound(null, pos, ImperfectMaterials.QUENCH_SIZZLE.get(), SoundSource.BLOCKS, 0.9F, 0.95F);
                    server.sendParticles(ParticleTypes.CLOUD, adj.getX() + 0.5, adj.getY() + 0.9, adj.getZ() + 0.5,
                            12, 0.22, 0.25, 0.22, 0.04);
                    sp.sendOverlayMessage(Component.translatable("machine.impmat.quench_trough.cooled_crucible"));
                    return InteractionResult.SUCCESS;
                }
            }
            sp.sendOverlayMessage(Component.translatable("machine.impmat.quench_trough.ready"));
        }
        return InteractionResult.SUCCESS;
    }
}
