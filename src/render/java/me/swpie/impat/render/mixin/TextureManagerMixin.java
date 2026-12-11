package me.swpie.impat.render.mixin;

import me.swpie.impat.render.FrameCapture;
import net.minecraft.client.renderer.texture.TextureManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(TextureManager.class)
abstract class TextureManagerMixin {
    // Keep the same initial atlas phase irrespective of how long login/chunk loading takes.
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true)
    private void lab$freezeAnimatedTextures(CallbackInfo ci) {
        if (FrameCapture.enabled()) ci.cancel();
    }
}
