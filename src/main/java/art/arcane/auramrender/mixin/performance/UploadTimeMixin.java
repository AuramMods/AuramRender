package art.arcane.auramrender.mixin.performance;

import art.arcane.auramrender.client.performance.FrameActivity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import static art.arcane.auramrender.client.performance.FrameActivity.Lane.*;

@Pseudo
@Mixin(targets = "me.cortex.voxy.client.core.rendering.util.UploadStream", remap = false)
abstract class UploadTimeMixin {
    @Unique private long auram$commit;
    @Unique private long auram$stream;

    @Inject(method = "tick()V", at = @At("HEAD"), require = 0)
    private void auram$streamBegin(CallbackInfo ci) { auram$stream = FrameActivity.start(); }

    @Inject(method = "tick()V", at = @At("RETURN"), require = 0)
    private void auram$streamEnd(CallbackInfo ci) { FrameActivity.finish(STREAM, auram$stream); }

    @Inject(method = "commit", at = @At("HEAD"), require = 0)
    private void auram$commitBegin(CallbackInfo ci) {
        auram$commit = FrameActivity.start();
    }

    @Inject(method = "commit", at = @At("RETURN"), require = 0)
    private void auram$commitEnd(CallbackInfo ci) {
        FrameActivity.finish(COMMIT, auram$commit);
    }

    @Inject(method = "upload(Lme/cortex/voxy/client/core/gl/GlBuffer;JJ)J", at = @At("RETURN"), require = 0)
    private void auram$bytes(@Coerce Object buffer, long offset, long bytes, CallbackInfoReturnable<Long> ci) {
        FrameActivity.upload(bytes);
    }
}
