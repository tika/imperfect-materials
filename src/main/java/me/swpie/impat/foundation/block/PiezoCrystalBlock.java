package me.swpie.impat.foundation.block;

import me.swpie.impat.ImperfectMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Lab-grown Piezoelectric Quartz Crystal: converts mechanical shock (strikes, footsteps,
 * or an adjacent Trip Hammer impact) into a brief 15-strength Redstone pulse, electric sparks,
 * and a crystalline chime.
 */
public final class PiezoCrystalBlock extends Block {
    public static final BooleanProperty PULSING = BooleanProperty.create("pulsing");
    private static final int PULSE_TICKS = 10;

    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(3, 0, 3, 13, 3, 13),
            Block.box(5, 3, 5, 11, 14, 11),
            Block.box(3, 3, 6, 5, 9, 10),
            Block.box(11, 3, 5, 13, 8, 9)
    );

    public PiezoCrystalBlock(Properties properties) {
        super(properties);
        registerDefaultState(stateDefinition.any().setValue(PULSING, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(PULSING);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    /** Triggers a piezoelectric pulse from any mechanical impact (click, footstep, or adjacent Trip Hammer). */
    public static void triggerPulse(ServerLevel level, BlockPos pos, BlockState state) {
        if (!state.is(ImperfectMaterials.PIEZO_CRYSTAL.get())) return;
        level.setBlock(pos, state.setValue(PULSING, true), Block.UPDATE_ALL);
        level.scheduleTick(pos, state.getBlock(), PULSE_TICKS);
        level.playSound(null, pos, ImperfectMaterials.PIEZO_CHIME.get(), SoundSource.BLOCKS, 0.75F, 1.0F);
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                pos.getX() + 0.5, pos.getY() + 0.75, pos.getZ() + 0.5,
                6, 0.2, 0.25, 0.2, 0.04);
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos,
                                               Player player, BlockHitResult hit) {
        if (level instanceof ServerLevel server) {
            triggerPulse(server, pos, state);
        }
        return InteractionResult.SUCCESS;
    }

    @Override
    public void stepOn(Level level, BlockPos pos, BlockState state, Entity entity) {
        if (level instanceof ServerLevel server && !state.getValue(PULSING)) {
            triggerPulse(server, pos, state);
        }
        super.stepOn(level, pos, state, entity);
    }

    @Override
    protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        if (state.getValue(PULSING)) {
            level.setBlock(pos, state.setValue(PULSING, false), Block.UPDATE_ALL);
        }
    }

    @Override
    protected boolean isSignalSource(BlockState state) {
        return true;
    }

    @Override
    protected int getSignal(BlockState state, BlockGetter level, BlockPos pos, Direction direction) {
        return state.getValue(PULSING) ? 15 : 0;
    }
}
