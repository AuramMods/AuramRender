package art.arcane.auramrender.mixin.performance;

import art.arcane.auramrender.client.performance.FrameActivity;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.gl.program.ComputeProgram", remap = false)
abstract class ComputeTimeMixin {
    @Unique private boolean auram$query;
    @Unique private long auram$start;
    @Inject(method = "dispatch", at = @At("HEAD"), require = 0)
    private void auram$begin(CallbackInfo ci) {
        auram$start = FrameActivity.start();
        auram$query = FrameActivity.beginProgram(true);
    }
    @Inject(method = "dispatch", at = @At("RETURN"), require = 0)
    private void auram$end(CallbackInfo ci) {
        FrameActivity.endGpu(auram$query);
        FrameActivity.finish(FrameActivity.Lane.COMPUTE, auram$start);
    }
}
