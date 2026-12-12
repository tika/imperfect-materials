package me.swpie.impat.foundation.item;

import me.swpie.impat.ImperfectMaterials;
import me.swpie.impat.foundation.block.AlloyCrucibleBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Shape-Memory Nitinol (Ni-Ti) Pickaxe: right-clicking any lit Campfire, Soul Campfire,
 * or hot Alloy Crucible triggers the martensite -> austenite phase transition, snapping
 * the worn blade back to 100% durability with a crystalline chime and cyan-gold sparks!
 */
public final class NitinolPickaxeItem extends Item {
    public NitinolPickaxeItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        ItemStack stack = context.getItemInHand();

        boolean isHeatSource = (state.is(Blocks.CAMPFIRE) || state.is(Blocks.SOUL_CAMPFIRE))
                && state.getValue(CampfireBlock.LIT);
        boolean isHotCrucible = state.is(ImperfectMaterials.ALLOY_CRUCIBLE.get())
                && state.getValue(AlloyCrucibleBlock.STAGE) >= 1;

        if (!isHeatSource && !isHotCrucible) {
            return InteractionResult.PASS;
        }
        if (stack.getDamageValue() <= 0) {
            if (context.getPlayer() instanceof ServerPlayer sp) {
                sp.sendOverlayMessage(Component.translatable("item.impmat.nitinol_pickaxe.already_intact"));
            }
            return InteractionResult.SUCCESS;
        }
        if (level instanceof ServerLevel server) {
            stack.setDamageValue(0);
            server.playSound(null, pos, ImperfectMaterials.PIEZO_CHIME.get(), SoundSource.PLAYERS, 0.85F, 1.3F);
            server.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                    pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5,
                    12, 0.25, 0.2, 0.25, 0.05);
            if (context.getPlayer() instanceof ServerPlayer sp) {
                sp.sendOverlayMessage(Component.translatable("item.impmat.nitinol_pickaxe.recovered"));
            }
        }
        return InteractionResult.SUCCESS;
    }
}
