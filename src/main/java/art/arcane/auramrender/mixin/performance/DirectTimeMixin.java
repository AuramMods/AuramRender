package art.arcane.auramrender.mixin.performance;

import art.arcane.auramrender.client.performance.FrameActivity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static art.arcane.auramrender.client.performance.FrameActivity.Lane.*;

@Pseudo
@Mixin(targets = "me.cortex.voxy.client.core.rendering.DirectLodTerrain", remap = false)
abstract class DirectTimeMixin {
    @Unique private long auram$capture;

    @Inject(method = "capture", at = @At("HEAD"), require = 0)
    private void auram$captureBegin(CallbackInfo ci) {
        auram$capture = FrameActivity.start();
    }

    @Inject(method = "capture", at = @At("RETURN"), require = 0)
    private void auram$captureEnd(CallbackInfo ci) {
        FrameActivity.finish(CAPTURE, auram$capture);
    }

    @Unique private long auram$update;

    @Inject(method = "update", at = @At("HEAD"), require = 0)
    private void auram$updateBegin(CallbackInfo ci) {
        auram$update = FrameActivity.start();
    }

    @Inject(method = "update", at = @At("RETURN"), require = 0)
    private void auram$updateEnd(CallbackInfo ci) {
        FrameActivity.finish(UPDATE, auram$update);
    }
}
