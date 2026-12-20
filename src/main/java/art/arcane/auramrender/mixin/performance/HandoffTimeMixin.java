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
@Mixin(targets = {"me.cortex.voxy.client.core.IrisVoxyRenderPipeline", "me.cortex.voxy.client.core.NormalRenderPipeline"}, remap = false)
abstract class HandoffTimeMixin {
    @Unique private long auram$handoff;
    @Unique private boolean auram$handoffGpu;

    @Inject(method = "postOpaquePreTranslucent", at = @At("HEAD"), require = 0)
    private void auram$handoffBegin(CallbackInfo ci) {
        auram$handoff = FrameActivity.start();
        auram$handoffGpu = FrameActivity.beginGpu(HANDOFF_GPU);
    }

    @Inject(method = "postOpaquePreTranslucent", at = @At("RETURN"), require = 0)
    private void auram$handoffEnd(CallbackInfo ci) {
        FrameActivity.endGpu(auram$handoffGpu);
        FrameActivity.finish(HANDOFF, auram$handoff);
    }

    @Unique private long auram$finish;
    @Unique private boolean auram$finishGpu;

    @Inject(method = "finish", at = @At("HEAD"), require = 0)
    private void auram$finishBegin(CallbackInfo ci) {
        auram$finish = FrameActivity.start();
        auram$finishGpu = FrameActivity.beginGpu(FINISH_GPU);
    }

    @Inject(method = "finish", at = @At("RETURN"), require = 0)
    private void auram$finishEnd(CallbackInfo ci) {
        FrameActivity.endGpu(auram$finishGpu);
        FrameActivity.finish(FINISH, auram$finish);
    }
}
