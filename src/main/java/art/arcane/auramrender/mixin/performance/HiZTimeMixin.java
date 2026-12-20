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
@Mixin(targets = "me.cortex.voxy.client.core.rendering.util.HiZBuffer", remap = false)
abstract class HiZTimeMixin {
    @Unique private long auram$hiz;
    @Unique private boolean auram$hizGpu;

    @Inject(method = "buildMipChain", at = @At("HEAD"), require = 0)
    private void auram$hizBegin(CallbackInfo ci) {
        auram$hiz = FrameActivity.start();
        auram$hizGpu = FrameActivity.beginGpu(HIZ_GPU);
    }

    @Inject(method = "buildMipChain", at = @At("RETURN"), require = 0)
    private void auram$hizEnd(CallbackInfo ci) {
        FrameActivity.endGpu(auram$hizGpu);
        FrameActivity.finish(HIZ, auram$hiz);
    }
}
