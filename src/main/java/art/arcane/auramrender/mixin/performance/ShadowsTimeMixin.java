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
@Mixin(targets = "net.irisshaders.iris.pipeline.IrisRenderingPipeline", remap = false)
abstract class ShadowsTimeMixin {
    @Unique private long auram$shadow;
    @Unique private boolean auram$shadowGpu;

    @Inject(method = "renderShadows", at = @At("HEAD"), require = 0)
    private void auram$shadowBegin(CallbackInfo ci) {
        auram$shadow = FrameActivity.start();
        auram$shadowGpu = FrameActivity.beginGpu(SHADOW_GPU);
    }

    @Inject(method = "renderShadows", at = @At("RETURN"), require = 0)
    private void auram$shadowEnd(CallbackInfo ci) {
        FrameActivity.endGpu(auram$shadowGpu);
        FrameActivity.finish(SHADOW, auram$shadow);
    }

    @Unique private long auram$finalize;

    @Inject(method = "finalizeLevelRendering", at = @At("HEAD"), require = 0)
    private void auram$finalizeBegin(CallbackInfo ci) {
        auram$finalize = FrameActivity.start();
    }

    @Inject(method = "finalizeLevelRendering", at = @At("RETURN"), require = 0)
    private void auram$finalizeEnd(CallbackInfo ci) {
        FrameActivity.finish(FINALIZE, auram$finalize);
    }

    @Inject(method = "destroy", at = @At("HEAD"), require = 0)
    private void auram$reload(CallbackInfo ci) { FrameActivity.clear(); }
}
