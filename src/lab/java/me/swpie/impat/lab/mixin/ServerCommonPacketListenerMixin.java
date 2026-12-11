package me.swpie.impat.lab.mixin;

import io.netty.channel.ChannelFutureListener;
import me.swpie.impat.lab.LabEffects;
import net.minecraft.network.protocol.Packet;
import net.minecraft.server.network.ServerCommonPacketListenerImpl;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerCommonPacketListenerImpl.class)
abstract class ServerCommonPacketListenerMixin {
    @Inject(method = "send(Lnet/minecraft/network/protocol/Packet;Lio/netty/channel/ChannelFutureListener;)V", at = @At("RETURN"))
    private void impmat$recordPlayerEffects(Packet<?> packet, ChannelFutureListener callback, CallbackInfo info) {
        if ((Object) this instanceof ServerGamePacketListenerImpl listener) {
            LabEffects.playerPacket(listener.getPlayer(), packet);
        }
    }
}
