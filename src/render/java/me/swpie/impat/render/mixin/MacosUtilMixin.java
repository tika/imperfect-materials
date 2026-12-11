package me.swpie.impat.render.mixin;

import com.mojang.blaze3d.platform.MacosUtil;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** With SDL's offscreen video driver there is no Cocoa app menu to edit, so the game's menu tweak would crash. */
@Mixin(MacosUtil.class)
abstract class MacosUtilMixin {
    @Inject(method = "disableCloseWindowMenuItem", at = @At("HEAD"), cancellable = true)
    private static void impmat$skipWithoutMenu(CallbackInfo ci) {
        if ("offscreen".equals(System.getenv("SDL_VIDEO_DRIVER"))) ci.cancel();
    }
}
