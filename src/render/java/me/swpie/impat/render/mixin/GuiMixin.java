package me.swpie.impat.render.mixin;

import me.swpie.impat.render.FrameCapture;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Gui.class)
abstract class GuiMixin {
    @Shadow @Final private GuiRenderState guiRenderState;

    // Suppress transient toasts and other overlay layers that F1 does not hide.
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void lab$hideUi(DeltaTracker tracker, boolean shouldRenderLevel, boolean resourcesLoaded, CallbackInfo ci) {
        if (FrameCapture.fixedCamera() != null) {
            guiRenderState.reset();
            guiRenderState.isHudHidden = true;
        }
    }
}
