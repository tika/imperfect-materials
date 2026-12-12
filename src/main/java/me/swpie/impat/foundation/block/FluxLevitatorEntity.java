package me.swpie.impat.foundation.block;

import me.swpie.impat.ImperfectMaterials;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Projects an 8-block frictionless quantum flux-pinning levitation field directly above the block. */
public final class FluxLevitatorEntity extends BlockEntity {
    public FluxLevitatorEntity(BlockPos pos, BlockState state) {
        super(ImperfectMaterials.FLUX_LEVITATOR_ENTITY.get(), pos, state);
    }

    void tick(ServerLevel level, BlockPos pos) {
        if ((level.getGameTime() % 6L) == 0L) {
            level.sendParticles(ParticleTypes.END_ROD,
                    pos.getX() + 0.5, pos.getY() + 0.9, pos.getZ() + 0.5,
                    1, 0.2, 0.05, 0.2, 0.06);
        }
        AABB column = new AABB(pos.getX(), pos.getY() + 0.8, pos.getZ(),
                pos.getX() + 1.0, pos.getY() + 9.0, pos.getZ() + 1.0);
        for (Entity e : level.getEntities((Entity) null, column, ent -> !ent.isShiftKeyDown())) {
            Vec3 v = e.getDeltaMovement();
            double nextY = Math.min(0.42, Math.max(v.y + 0.12, 0.22));
            e.setDeltaMovement(v.x, nextY, v.z);
            e.fallDistance = 0.0F;
            e.hurtMarked = true;
        }
    }
}
