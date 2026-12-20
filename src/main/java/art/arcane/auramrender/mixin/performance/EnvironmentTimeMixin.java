package art.arcane.auramrender.mixin.performance;

import art.arcane.auramrender.client.performance.FrameActivity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "net.karto.mc2.mc2_interactivefoliage.gpu.GpuFoliageRenderer", remap = false)
abstract class FoliageTimeMixin {
    @Unique private static long auram$nearest;

    @Inject(method = "buildNearest", at = @At("HEAD"), require = 0)
    private static void auram$begin(CallbackInfo ci) { auram$nearest = FrameActivity.start(); }

    @Inject(method = "buildNearest", at = @At("RETURN"), require = 0)
    private static void auram$end(CallbackInfo ci) { FrameActivity.finish(FrameActivity.Lane.FOLIAGE, auram$nearest); }
}

@Pseudo
@Mixin(targets = "com.lightdust.client.environment.GlobalWindGrid", remap = false)
abstract class WindTimeMixin {
    @Unique private static long auram$wind;

    @Inject(method = "tick", at = @At("HEAD"), require = 0)
    private static void auram$begin(CallbackInfo ci) { auram$wind = FrameActivity.start(); }

    @Inject(method = "tick", at = @At("RETURN"), require = 0)
    private static void auram$end(CallbackInfo ci) { FrameActivity.finish(FrameActivity.Lane.WIND, auram$wind); }
}

@Pseudo
@Mixin(targets = "fr.clixmods.livinghorizon.LivingHorizonClient", remap = false)
abstract class HorizonTimeMixin {
    @Unique private static long auram$horizon;

    @Inject(method = "tick", at = @At("HEAD"), require = 0)
    private static void auram$begin(CallbackInfo ci) { auram$horizon = FrameActivity.start(); }

    @Inject(method = "tick", at = @At("RETURN"), require = 0)
    private static void auram$end(CallbackInfo ci) { FrameActivity.finish(FrameActivity.Lane.HORIZON, auram$horizon); }
}
