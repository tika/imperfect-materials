package me.swpie.impat.foundation.block;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Self-Healing Hydraulic Roman Concrete (Quicklime + Sand + Volcanic Sulfur/Ash):
 * When cracked, touching adjacent water or rain recrystallizes the embedded lime clasts,
 * automatically sealing fractures back to intact masonry!
 */
public final class RomanConcreteBlock extends Block {
    public static final BooleanProperty CRACKED = BooleanProperty.create("cracked");

    public RomanConcreteBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(CRACKED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(CRACKED);
    }

    @Override
    protected boolean isRandomlyTicking(BlockState state) {
        return state.getValue(CRACKED);
    }

    @Override
    protected void randomTick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(CRACKED) && isWet(level, pos)) {
            heal(level, pos, state);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(CRACKED) && isWet(level, pos)) {
            heal(level, pos, state);
        }
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server && state.getValue(CRACKED) && isWet(server, pos)) {
            heal(server, pos, state);
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }

    private static boolean isWet(ServerLevel level, BlockPos pos) {
        if (level.isRainingAt(pos.above())) return true;
        for (Direction d : Direction.values()) {
            if (level.getFluidState(pos.relative(d)).is(Fluids.WATER)) return true;
        }
        return false;
    }

    private static void heal(ServerLevel level, BlockPos pos, BlockState state) {
        level.setBlock(pos, state.setValue(CRACKED, false), Block.UPDATE_ALL);
        level.playSound(null, pos, SoundEvents.CALCITE_PLACE, SoundSource.BLOCKS, 0.7F, 1.2F);
        level.sendParticles(ParticleTypes.WAX_ON, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                6, 0.35, 0.35, 0.35, 0.02);
    }
}
