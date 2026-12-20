package art.arcane.auramrender.mixin.performance;

import art.arcane.auramrender.client.performance.FrameActivity;
import com.mojang.blaze3d.systems.RenderSystem;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import static art.arcane.auramrender.client.performance.FrameActivity.Lane.*;

@Mixin(value = RenderSystem.class, remap = false, priority = 900)
abstract class PacingMixin {
    @Unique private static long auram$flip, auram$swap, auram$queue;

    @Inject(method = "flipFrame", at = @At("HEAD"))
    private static void auram$flipBegin(CallbackInfo ci) { auram$flip = FrameActivity.start(); }

    @Inject(method = "flipFrame", at = @At("RETURN"))
    private static void auram$flipEnd(CallbackInfo ci) { FrameActivity.finish(FLIP, auram$flip); }

    @Inject(method = "replayQueue", at = @At("HEAD"))
    private static void auram$queueBegin(CallbackInfo ci) { auram$queue = FrameActivity.start(); }

    @Inject(method = "replayQueue", at = @At("RETURN"))
    private static void auram$queueEnd(CallbackInfo ci) { FrameActivity.finish(QUEUE, auram$queue); }

    @Inject(method = "limitDisplayFPS", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwWaitEventsTimeout(D)V"), require = 0)
    private static void auram$waitBegin(CallbackInfo ci) { FrameActivity.beginWait(); }

    @Inject(method = "limitDisplayFPS", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwWaitEventsTimeout(D)V", shift = At.Shift.AFTER), require = 0)
    private static void auram$waitEnd(CallbackInfo ci) { FrameActivity.endWait(); }

    @Inject(method = "flipFrame", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwSwapBuffers(J)V"), require = 0)
    private static void auram$swapBegin(CallbackInfo ci) { auram$swap = FrameActivity.start(); }

    @Inject(method = "flipFrame", at = @At(value = "INVOKE", target = "Lorg/lwjgl/glfw/GLFW;glfwSwapBuffers(J)V", shift = At.Shift.AFTER), require = 0)
    private static void auram$swapEnd(CallbackInfo ci) { FrameActivity.vanillaSwap(auram$swap); }
}
