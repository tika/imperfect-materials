package me.swpie.impat.foundation.block;

import me.swpie.impat.ImperfectMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Non-Newtonian Shear-Thickening (Dilatant) Polymer Pad:
 * Soft under gentle footsteps, instantly locks rigid on high-speed impact to absorb
 * 100% of fall damage from any height with a damped elastomeric thump.
 */
public final class DilatantPadBlock extends Block {
    public static final BooleanProperty HARDENED = BooleanProperty.create("hardened");
    private static final int LOCK_TICKS = 8;
    private static final VoxelShape SHAPE = Block.box(0, 0, 0, 16, 4, 16);

    public DilatantPadBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(HARDENED, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(HARDENED);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public void fallOn(Level level, BlockState state, BlockPos pos, Entity entity, double fallDistance) {
        // Absorb 100% of kinetic impact via shear-thickening lock-up
        entity.causeFallDamage(fallDistance, 0.0F, level.damageSources().fall());
        if (level instanceof ServerLevel server && fallDistance >= 1.5) {
            server.setBlock(pos, state.setValue(HARDENED, true), Block.UPDATE_ALL);
            server.scheduleTick(pos, this, LOCK_TICKS);
            server.playSound(null, pos, ImperfectMaterials.DILATANT_ABSORB.get(), SoundSource.BLOCKS, 0.85F, 1.0F);
            server.sendParticles(ParticleTypes.CLOUD,
                    pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5,
                    8, 0.35, 0.05, 0.35, 0.03);
        }
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(HARDENED)) {
            level.setBlock(pos, state.setValue(HARDENED, false), Block.UPDATE_ALL);
        }
    }
}
