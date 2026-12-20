package art.arcane.auramrender.mixin.performance;

import art.arcane.auramrender.client.performance.FrameActivity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import static art.arcane.auramrender.client.performance.FrameActivity.Lane.*;

@Pseudo
@Mixin(targets = "me.cortex.voxy.client.core.AbstractRenderPipeline", remap = false)
abstract class PipelineTimeMixin {
    @Unique private long auram$pipeline;

    @Inject(method = "runPipeline", at = @At("HEAD"), require = 0)
    private void auram$pipelineBegin(CallbackInfo ci) {
        auram$pipeline = FrameActivity.start();
    }

    @Inject(method = "runPipeline", at = @At("RETURN"), require = 0)
    private void auram$pipelineEnd(CallbackInfo ci) {
        FrameActivity.finish(PIPELINE, auram$pipeline);
    }

    @Unique private long auram$depth;
    @Unique private boolean auram$depthGpu;

    @Inject(method = "initDepthStencil", at = @At("HEAD"), require = 0)
    private void auram$depthBegin(CallbackInfoReturnable<Integer> ci) {
        auram$depth = FrameActivity.start();
        auram$depthGpu = FrameActivity.beginGpu(DEPTH_GPU);
    }

    @Inject(method = "initDepthStencil", at = @At("RETURN"), require = 0)
    private void auram$depthEnd(CallbackInfoReturnable<Integer> ci) {
        FrameActivity.endGpu(auram$depthGpu);
        FrameActivity.finish(DEPTH, auram$depth);
    }

    @Unique private long auram$primary;

    @Inject(method = "innerPrimaryWork", at = @At("HEAD"), require = 0)
    private void auram$primaryBegin(CallbackInfo ci) {
        auram$primary = FrameActivity.start();
    }

    @Inject(method = "innerPrimaryWork", at = @At("RETURN"), require = 0)
    private void auram$primaryEnd(CallbackInfo ci) {
        FrameActivity.finish(PRIMARY, auram$primary);
    }
}
