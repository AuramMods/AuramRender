package art.arcane.auramrender.mixin.performance;

import art.arcane.auramrender.client.performance.FrameActivity;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalLongRef;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import static art.arcane.auramrender.client.performance.FrameActivity.Lane.*;

@Pseudo
@Mixin(targets = "art.arcane.auramflow.display.Display", remap = false)
abstract class FlowTimeMixin {
    @Unique private static long auram$source;

    @ModifyExpressionValue(method = "begin", at = @At(value = "INVOKE", target = "Ljava/lang/System;nanoTime()J", ordinal = 0), require = 0)
    private static long auram$source(long start) {
        auram$source = start;
        return start;
    }

    @Unique private static long auram$flow;
    @Unique private long auram$submit;

    @Inject(method = "swap", at = @At("HEAD"), require = 0)
    private static void auram$begin(CallbackInfo ci) {
        auram$flow = FrameActivity.start();
        FrameActivity.submitted(auram$source);
    }

    @Inject(method = "swap", at = @At("RETURN"), require = 0)
    private static void auram$end(CallbackInfo ci) { FrameActivity.finish(FLOW, auram$flow); }

    @Inject(method = "submit", at = @At("HEAD"), require = 0)
    private void auram$submitBegin(CallbackInfo ci) {
        auram$submit = FrameActivity.start();
    }

    @Inject(method = "submit", at = @At("RETURN"), require = 0)
    private void auram$submitEnd(CallbackInfo ci) { FrameActivity.finish(SUBMIT, auram$submit); }
}

@Pseudo
@Mixin(targets = "art.arcane.auramflow.display.Output", remap = false)
abstract class OutputTimeMixin {
    @Inject(method = "present", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwSwapBuffers(J)V"), require = 0)
    private static void auram$swapBegin(CallbackInfoReturnable<Boolean> ci,
            @Share("swap") LocalLongRef start) {
        start.set(FrameActivity.backgroundStart());
    }

    @Inject(method = "present", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwSwapBuffers(J)V", shift = At.Shift.AFTER), require = 0)
    private static void auram$swapEnd(CallbackInfoReturnable<Boolean> ci,
            @Share("swap") LocalLongRef start) {
        FrameActivity.swapEnd(start.get());
    }
}

@Pseudo
@Mixin(targets = "art.arcane.auramflow.display.Presenter", remap = false)
abstract class PresenterTimeMixin {
    @Unique private long auram$acquire, auram$park;

    @Inject(method = "acquire", at = @At("HEAD"), require = 0)
    private void auram$begin(CallbackInfoReturnable<?> ci) { auram$acquire = FrameActivity.start(); }

    @Inject(method = "acquire", at = @At("RETURN"), require = 0)
    private void auram$end(CallbackInfoReturnable<?> ci) { FrameActivity.finish(ACQUIRE, auram$acquire); }

    @Inject(method = {"rest", "present"}, at = @At(value = "INVOKE", target = "Ljava/util/concurrent/locks/LockSupport;parkNanos(J)V"), require = 0)
    private void auram$parkBegin(CallbackInfo ci) { auram$park = FrameActivity.backgroundStart(); }

    @Inject(method = {"rest", "present"}, at = @At(value = "INVOKE", target = "Ljava/util/concurrent/locks/LockSupport;parkNanos(J)V", shift = At.Shift.AFTER), require = 0)
    private void auram$parkEnd(CallbackInfo ci) { FrameActivity.backgroundEnd(REST, auram$park); }
}

@Pseudo
@Mixin(targets = "art.arcane.auramflow.FrameMeter", remap = false)
abstract class PresentationCountMixin {
    @Inject(method = "presented", at = @At("HEAD"), require = 0)
    private void auram$presented(long time, @Coerce Object kind, long source, long ready, long start, float phase, CallbackInfo ci) {
        FrameActivity.presented(kind, time, source, ready, start);
    }
}
