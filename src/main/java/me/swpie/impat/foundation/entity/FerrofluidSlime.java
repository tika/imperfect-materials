package me.swpie.impat.foundation.entity;

import me.swpie.impat.ImperfectMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.entity.monster.Slime;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Living liquid-metal Ferrofluid Slime (native zero-dependency entity).
 * Exhibits magnetic Rosensweig instability near Dynamos, Flux Levitators, Copper Cables,
 * or Redstone Blocks: emits electric-cyan sparks and pulls itself toward the magnetic field!
 */
public final class FerrofluidSlime extends Slime {
    public FerrofluidSlime(EntityType<? extends Slime> type, Level level) {
        super(type, level);
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Monster.createMonsterAttributes()
                .add(Attributes.MAX_HEALTH, 16.0)
                .add(Attributes.MOVEMENT_SPEED, 0.32)
                .add(Attributes.ATTACK_DAMAGE, 3.0)
                .add(Attributes.ARMOR, 4.0);
    }

    @Override
    protected ParticleOptions getParticleType() {
        return ParticleTypes.ELECTRIC_SPARK;
    }

    @Override
    public void tick() {
        super.tick();
        if (level() instanceof ServerLevel server && (tickCount % 10) == 0) {
            BlockPos magnet = findNearbyMagneticBlock(server, blockPosition());
            if (magnet != null) {
                // Rosensweig spike sparks + gentle magnetic pull toward the field source
                server.sendParticles(ParticleTypes.ELECTRIC_SPARK,
                        getX(), getY() + getBbHeight() * 0.6, getZ(),
                        3, 0.25, 0.2, 0.25, 0.04);
                Vec3 dir = Vec3.atCenterOf(magnet).subtract(position());
                if (dir.lengthSqr() > 1.2) {
                    Vec3 pull = dir.normalize().scale(0.08);
                    setDeltaMovement(getDeltaMovement().add(pull.x, 0.0, pull.z));
                }
            }
        }
    }

    private static BlockPos findNearbyMagneticBlock(ServerLevel level, BlockPos origin) {
        for (BlockPos p : BlockPos.betweenClosed(origin.offset(-5, -2, -5), origin.offset(5, 2, 5))) {
            BlockState st = level.getBlockState(p);
            if (st.is(ImperfectMaterials.DYNAMO.get())
                    || st.is(ImperfectMaterials.FLUX_LEVITATOR.get())
                    || st.is(ImperfectMaterials.COPPER_CABLE.get())
                    || st.is(Blocks.REDSTONE_BLOCK)) {
                return p.immutable();
            }
        }
        return null;
    }
}
