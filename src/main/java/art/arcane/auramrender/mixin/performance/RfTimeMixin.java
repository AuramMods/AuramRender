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
@Mixin(targets = "dev.auram.photon.compat.rf.PreparedRfStreaks", remap = false)
abstract class RfTimeMixin {
    @Unique private long auram$dispatch;

    @Inject(method = "prepareFrame", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL43C;glDispatchCompute(III)V"), require = 0)
    private void auram$dispatchBegin(CallbackInfo ci) { auram$dispatch = FrameActivity.start(); }

    @Inject(method = "prepareFrame", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL43C;glDispatchCompute(III)V", shift = At.Shift.AFTER), require = 0)
    private void auram$dispatchEnd(CallbackInfo ci) { FrameActivity.finish(RF_COMPUTE, auram$dispatch); }

    @Unique private long auram$rf;
    @Unique private boolean auram$rfGpu;

    @Inject(method = "prepareFrame", at = @At("HEAD"), require = 0)
    private void auram$rfBegin(CallbackInfo ci) {
        auram$rf = FrameActivity.start();
        auram$rfGpu = FrameActivity.beginGpu(RF_GPU);
    }

    @Inject(method = "prepareFrame", at = @At("RETURN"), require = 0)
    private void auram$rfEnd(CallbackInfo ci) {
        FrameActivity.endGpu(auram$rfGpu);
        FrameActivity.finish(RF, auram$rf);
    }
}
