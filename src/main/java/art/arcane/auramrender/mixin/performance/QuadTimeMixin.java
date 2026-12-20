package art.arcane.auramrender.mixin.performance;

import art.arcane.auramrender.client.performance.FrameActivity;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.pathways.FullScreenQuadRenderer", remap = false)
abstract class QuadTimeMixin {
    @Unique private boolean auram$query;
    @Inject(method = "renderQuad", at = @At("HEAD"), require = 0)
    private void auram$begin(CallbackInfo ci) { auram$query = FrameActivity.beginProgram(false); }
    @Inject(method = "renderQuad", at = @At("RETURN"), require = 0)
    private void auram$end(CallbackInfo ci) { FrameActivity.endGpu(auram$query); }
}
