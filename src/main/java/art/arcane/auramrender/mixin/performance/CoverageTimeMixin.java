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
@Mixin(targets = "me.cortex.voxy.client.core.rendering.NearTerrainCoverage", remap = false)
abstract class CoverageTimeMixin {
    @Unique private long auram$coverage;

    @Inject(method = "upload(Lme/cortex/voxy/client/core/rendering/Viewport;Z)V", at = @At("HEAD"), require = 0)
    private void auram$coverageBegin(CallbackInfo ci) {
        auram$coverage = FrameActivity.start();
    }

    @Inject(method = "upload(Lme/cortex/voxy/client/core/rendering/Viewport;Z)V", at = @At("RETURN"), require = 0)
    private void auram$coverageEnd(CallbackInfo ci) {
        FrameActivity.finish(COVERAGE, auram$coverage);
    }
}
