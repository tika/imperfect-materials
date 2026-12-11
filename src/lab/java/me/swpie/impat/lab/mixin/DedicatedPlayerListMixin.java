package me.swpie.impat.lab.mixin;

import me.swpie.impat.lab.LabEngine;
import net.minecraft.server.dedicated.DedicatedPlayerList;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.players.NameAndId;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(DedicatedPlayerList.class)
abstract class DedicatedPlayerListMixin {
    @Shadow public abstract DedicatedServer getServer();

    @Inject(method = "isWhiteListed", at = @At("HEAD"), cancellable = true)
    private void lab$allowReservedSpectator(NameAndId player, CallbackInfoReturnable<Boolean> cir) {
        if (LabEngine.allowsFramePlayer(getServer(), player)) cir.setReturnValue(true);
    }
}
