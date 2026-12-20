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
@Mixin(targets = "dev.auram.photon.compat.lpv.RasterLightVolume", remap = false)
abstract class FloodTimeMixin {
    @Unique private long auram$transport;

    @Inject(method = "runTransport", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL43C;glDispatchCompute(III)V"), require = 0)
    private void auram$dispatch(CallbackInfo ci) { auram$transport = FrameActivity.start(); }

    @Inject(method = "runTransport", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL43C;glDispatchCompute(III)V", shift = At.Shift.AFTER), require = 0)
    private void auram$dispatched(CallbackInfo ci) { FrameActivity.finish(LPV_COMPUTE, auram$transport); }

    @Inject(method = "runTransport", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL43C;glDrawArraysInstanced(IIII)V"), require = 0)
    private void auram$draw(CallbackInfo ci) { auram$transport = FrameActivity.start(); }

    @Inject(method = "runTransport", at = @At(value = "INVOKE", target = "Lorg/lwjgl/opengl/GL43C;glDrawArraysInstanced(IIII)V", shift = At.Shift.AFTER), require = 0)
    private void auram$drawn(CallbackInfo ci) { FrameActivity.finish(LPV_RASTER, auram$transport); }

    @Unique private long auram$flood;
    @Unique private boolean auram$floodGpu;

    @Inject(method = "propagate", at = @At("HEAD"), require = 0)
    private void auram$floodBegin(CallbackInfo ci) {
        auram$flood = FrameActivity.start();
        auram$floodGpu = FrameActivity.beginGpu(FLOOD_GPU);
    }

    @Inject(method = "propagate", at = @At("RETURN"), require = 0)
    private void auram$floodEnd(CallbackInfo ci) {
        FrameActivity.endGpu(auram$floodGpu);
        FrameActivity.finish(FLOOD, auram$flood);
    }

    @Unique private long auram$occupancy;
    @Unique private boolean auram$occupancyGpu;

    @Inject(method = {"begin", "replay", "replayEntities"}, at = @At("HEAD"), require = 0)
    private void auram$occupancyBegin(CallbackInfo ci) {
        auram$occupancy = FrameActivity.start();
        auram$occupancyGpu = FrameActivity.beginGpu(OCCUPANCY_GPU);
    }

    @Inject(method = {"begin", "replay", "replayEntities"}, at = @At("RETURN"), require = 0)
    private void auram$occupancyEnd(CallbackInfo ci) {
        FrameActivity.endGpu(auram$occupancyGpu);
        FrameActivity.finish(OCCUPANCY, auram$occupancy);
    }
}
