package me.swpie.impat.render.mixin;

import me.swpie.impat.render.FrameCapture;
import net.minecraft.client.Camera;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Camera.class)
abstract class CameraMixin {
    @Shadow protected abstract void setPosition(Vec3 position);
    @Shadow protected abstract void setRotation(float yaw, float pitch, float roll);

    // The spectator loads the actual scene; the projection uses exact coordinates instead
    // of interpolating the spectator's network position and eye height on the client clock.
    @Inject(method = "alignWithEntity", at = @At("TAIL"))
    private void lab$alignCamera(float partialTick, CallbackInfo ci) {
        var camera = FrameCapture.fixedCamera();
        if (camera == null) return;
        setPosition(new Vec3(camera.x(), camera.y(), camera.z()));
        setRotation(camera.yaw(), camera.pitch(), 0.0F);
    }
}
