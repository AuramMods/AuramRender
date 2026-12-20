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
@Mixin(targets = "me.cortex.voxy.client.core.VoxyRenderSystem", remap = false)
abstract class VoxyTimeMixin {
    @Inject(method = "shutdown", at = @At("HEAD"), require = 0)
    private void auram$shutdown(CallbackInfo ci) { FrameActivity.clear(); }

    @Unique private long auram$lod;
    @Unique private boolean auram$lodGpu;
    @Unique private long auram$tail, auram$bakery;
    private static final String RUN = "Lme/cortex/voxy/client/core/AbstractRenderPipeline;runPipeline("
            + "Lme/cortex/voxy/client/core/rendering/Viewport;III)V";
    private static final String BAKE = "Lme/cortex/voxy/client/core/model/ModelBakerySubsystem;tick(J)V";

    @Inject(method = "renderOpaque", at = @At("HEAD"), require = 0)
    private void auram$lodBegin(CallbackInfo ci) {
        auram$lod = FrameActivity.start();
        auram$tail = 0;
        auram$lodGpu = FrameActivity.beginGpu(LOD_GPU);
    }

    @Inject(method = "renderOpaque", at = @At(value = "INVOKE", target = RUN), require = 0)
    private void auram$before(CallbackInfo ci) { FrameActivity.finish(PRE_PIPELINE, auram$lod); }

    @Inject(method = "renderOpaque", at = @At(value = "INVOKE", target = RUN, shift = At.Shift.AFTER), require = 0)
    private void auram$after(CallbackInfo ci) { auram$tail = FrameActivity.start(); }

    @Inject(method = "renderOpaque", at = @At(value = "INVOKE", target = BAKE), require = 0)
    private void auram$baking(CallbackInfo ci) { auram$bakery = FrameActivity.start(); }

    @Inject(method = "renderOpaque", at = @At(value = "INVOKE", target = BAKE, shift = At.Shift.AFTER), require = 0)
    private void auram$baked(CallbackInfo ci) { FrameActivity.finish(BAKERY, auram$bakery); }

    @Inject(method = "renderOpaque", at = @At("RETURN"), require = 0)
    private void auram$lodEnd(CallbackInfo ci) {
        FrameActivity.finish(POST_PIPELINE, auram$tail);
        FrameActivity.endGpu(auram$lodGpu);
        FrameActivity.finish(LOD, auram$lod);
    }

    @Unique private long auram$casters;
    @Unique private boolean auram$castersGpu;

    @Inject(method = "renderShadowCasters", at = @At("HEAD"), require = 0)
    private void auram$castersBegin(CallbackInfo ci) {
        auram$casters = FrameActivity.start();
        auram$castersGpu = FrameActivity.beginGpu(CASTERS_GPU);
    }

    @Inject(method = "renderShadowCasters", at = @At("RETURN"), require = 0)
    private void auram$castersEnd(CallbackInfo ci) {
        FrameActivity.endGpu(auram$castersGpu);
        FrameActivity.finish(CASTERS, auram$casters);
    }
}
