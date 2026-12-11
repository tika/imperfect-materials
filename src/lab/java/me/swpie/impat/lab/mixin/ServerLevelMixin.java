package me.swpie.impat.lab.mixin;

import me.swpie.impat.lab.LabEffects;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.protocol.game.ClientboundLevelParticlesPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.ModifyArgs;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import org.spongepowered.asm.mixin.injection.invoke.arg.Args;

@Mixin(ServerLevel.class)
abstract class ServerLevelMixin {
    // Intercept each broadcast once, after the sound event has had a chance to change or cancel it.
    @ModifyArgs(method = "playSeededSound", at = @At(value = "INVOKE", target =
            "Lnet/minecraft/server/players/PlayerList;broadcast(Lnet/minecraft/world/entity/player/Player;DDDDLnet/minecraft/resources/ResourceKey;Lnet/minecraft/network/protocol/Packet;)V"))
    private void impmat$recordSound(Args args) {
        LabEffects.broadcastSound((ServerLevel) (Object) this, args.get(1), args.get(2), args.get(3), args.get(6));
    }

    // The broadcast overloads funnel here. Record one effect rather than one packet per viewer.
    @Inject(method = "sendParticles(Lnet/minecraft/core/particles/ParticleOptions;ZZDDDIDDDDDDLnet/minecraft/network/protocol/game/ClientboundLevelParticlesPacket$RandomizationType;)I",
            at = @At("HEAD"))
    private void impmat$recordParticles(ParticleOptions particle, boolean overrideLimiter, boolean alwaysShow,
                                       double x, double y, double z, int count, double xDist, double yDist, double zDist,
                                       double xSpeed, double ySpeed, double zSpeed,
                                       ClientboundLevelParticlesPacket.RandomizationType randomization,
                                       CallbackInfoReturnable<Integer> callback) {
        LabEffects.particles((ServerLevel) (Object) this, null, particle, x, y, z, count);
    }

    @Inject(method = "sendParticles(Lnet/minecraft/server/level/ServerPlayer;Lnet/minecraft/core/particles/ParticleOptions;ZZDDDIDDDD)Z",
            at = @At("RETURN"))
    private void impmat$recordPlayerParticles(ServerPlayer player, ParticleOptions particle, boolean overrideLimiter,
                                             boolean alwaysShow, double x, double y, double z, int count,
                                             double xDist, double yDist, double zDist, double speed,
                                             CallbackInfoReturnable<Boolean> callback) {
        if (callback.getReturnValue()) LabEffects.particles((ServerLevel) (Object) this, player, particle, x, y, z, count);
    }
}
