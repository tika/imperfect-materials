package me.swpie.impat.foundation.block;

import me.swpie.impat.ImperfectMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Natural volcanic Sulfur Vent (fumarole): emits ambient sulfur steam plumes and lets players
 * bottle Sulfur Dioxide (SO2) gas directly from the earth using a Glass Gas Bottle.
 */
public final class SulfurVentBlock extends Block {
    private static final VoxelShape SHAPE = Shapes.or(
            Block.box(1, 0, 1, 15, 7, 15),
            Block.box(3, 7, 3, 13, 12, 13),
            Block.box(5, 12, 5, 11, 15, 11)
    );

    public SulfurVentBlock(Properties properties) {
        super(properties);
    }

    @Override
    protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) {
        return SHAPE;
    }

    @Override
    public void animateTick(BlockState state, Level level, BlockPos pos, RandomSource random) {
        if (random.nextInt(3) == 0) {
            level.addParticle(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                    pos.getX() + 0.5 + (random.nextDouble() - 0.5) * 0.25,
                    pos.getY() + 1.05,
                    pos.getZ() + 0.5 + (random.nextDouble() - 0.5) * 0.25,
                    0.0, 0.04, 0.0);
        }
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos,
                                          Player player, InteractionHand hand, BlockHitResult hit) {
        if (stack.is(ImperfectMaterials.GAS_BOTTLE.get())) {
            if (level instanceof ServerLevel server && player instanceof ServerPlayer sp) {
                stack.consume(1, sp);
                sp.getInventory().placeItemBackInInventory(new ItemStack(ImperfectMaterials.SO2_BOTTLE.get()), false);
                server.playSound(null, pos, ImperfectMaterials.VENT_HISS.get(), SoundSource.BLOCKS, 0.8F, 1.0F);
                server.sendParticles(ParticleTypes.CAMPFIRE_COSY_SMOKE,
                        pos.getX() + 0.5, pos.getY() + 1.1, pos.getZ() + 0.5,
                        6, 0.15, 0.15, 0.15, 0.03);
                sp.sendOverlayMessage(Component.translatable("machine.impmat.sulfur_vent.captured"));
            }
            return InteractionResult.SUCCESS;
        }
        return InteractionResult.PASS;
    }
}
