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
@Mixin(targets = "me.cortex.voxy.client.core.rendering.section.backend.mdic.MDICSectionRenderer", remap = false)
abstract class ListsTimeMixin {
    @Unique private long auram$opaque;
    @Unique private boolean auram$opaqueGpu;

    @Inject(method = "renderOpaque(Lme/cortex/voxy/client/core/rendering/section/backend/mdic/MDICViewport;)V", at = @At("HEAD"), require = 0)
    private void auram$opaqueBegin(CallbackInfo ci) {
        auram$opaque = FrameActivity.start();
        auram$opaqueGpu = FrameActivity.beginGpu(OPAQUE_GPU);
    }

    @Inject(method = "renderOpaque(Lme/cortex/voxy/client/core/rendering/section/backend/mdic/MDICViewport;)V", at = @At("RETURN"), require = 0)
    private void auram$opaqueEnd(CallbackInfo ci) {
        FrameActivity.endGpu(auram$opaqueGpu);
        FrameActivity.finish(OPAQUE, auram$opaque);
    }

    @Unique private long auram$build;
    @Unique private boolean auram$buildGpu;

    @Inject(method = "buildDrawCalls(Lme/cortex/voxy/client/core/rendering/section/backend/mdic/MDICViewport;)V", at = @At("HEAD"), require = 0)
    private void auram$buildBegin(CallbackInfo ci) {
        auram$build = FrameActivity.start();
        auram$buildGpu = FrameActivity.beginGpu(BUILD_GPU);
    }

    @Inject(method = "buildDrawCalls(Lme/cortex/voxy/client/core/rendering/section/backend/mdic/MDICViewport;)V", at = @At("RETURN"), require = 0)
    private void auram$buildEnd(CallbackInfo ci) {
        FrameActivity.endGpu(auram$buildGpu);
        FrameActivity.finish(BUILD, auram$build);
    }

    @Unique private long auram$temporal;
    @Unique private boolean auram$temporalGpu;

    @Inject(method = "renderTemporal(Lme/cortex/voxy/client/core/rendering/section/backend/mdic/MDICViewport;)V", at = @At("HEAD"), require = 0)
    private void auram$temporalBegin(CallbackInfo ci) {
        auram$temporal = FrameActivity.start();
        auram$temporalGpu = FrameActivity.beginGpu(TEMPORAL_GPU);
    }

    @Inject(method = "renderTemporal(Lme/cortex/voxy/client/core/rendering/section/backend/mdic/MDICViewport;)V", at = @At("RETURN"), require = 0)
    private void auram$temporalEnd(CallbackInfo ci) {
        FrameActivity.endGpu(auram$temporalGpu);
        FrameActivity.finish(TEMPORAL, auram$temporal);
    }

    @Unique private long auram$translucent;
    @Unique private boolean auram$translucentGpu;

    @Inject(method = "renderTranslucent(Lme/cortex/voxy/client/core/rendering/section/backend/mdic/MDICViewport;)V", at = @At("HEAD"), require = 0)
    private void auram$translucentBegin(CallbackInfo ci) {
        auram$translucent = FrameActivity.start();
        auram$translucentGpu = FrameActivity.beginGpu(TRANSLUCENT_GPU);
    }

    @Inject(method = "renderTranslucent(Lme/cortex/voxy/client/core/rendering/section/backend/mdic/MDICViewport;)V", at = @At("RETURN"), require = 0)
    private void auram$translucentEnd(CallbackInfo ci) {
        FrameActivity.endGpu(auram$translucentGpu);
        FrameActivity.finish(TRANSLUCENT, auram$translucent);
    }

    @Inject(method = {"renderTerrain", "drawTranslucentList", "renderShadowCasters"}, at = @At(value = "INVOKE",
            target = "Lorg/lwjgl/opengl/ARBIndirectParameters;glMultiDrawElementsIndirectCountARB(IIJJII)V"), require = 0)
    private void auram$multiDraw(CallbackInfo ci) { FrameActivity.draw(); }

    @Inject(method = "buildDrawCalls", at = @At(value = "INVOKE",
            target = "Lorg/lwjgl/opengl/GL43;glDrawElementsIndirect(IIJ)V"), require = 0)
    private void auram$indirect(CallbackInfo ci) { FrameActivity.draw(); }
}
