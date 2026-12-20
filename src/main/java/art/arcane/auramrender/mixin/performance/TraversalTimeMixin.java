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
@Mixin(targets = "me.cortex.voxy.client.core.rendering.hierachical.HierarchicalOcclusionTraverser", remap = false)
abstract class TraversalTimeMixin {
    @Unique private long auram$traverse;
    @Unique private boolean auram$traverseGpu;

    @Inject(method = "doTraversal(Lme/cortex/voxy/client/core/rendering/Viewport;)V", at = @At("HEAD"), require = 0)
    private void auram$traverseBegin(CallbackInfo ci) {
        auram$traverse = FrameActivity.start();
        auram$traverseGpu = FrameActivity.beginGpu(TRAVERSE_GPU);
    }

    @Inject(method = "doTraversal(Lme/cortex/voxy/client/core/rendering/Viewport;)V", at = @At("RETURN"), require = 0)
    private void auram$traverseEnd(CallbackInfo ci) {
        FrameActivity.endGpu(auram$traverseGpu);
        FrameActivity.finish(TRAVERSE, auram$traverse);
    }
}
