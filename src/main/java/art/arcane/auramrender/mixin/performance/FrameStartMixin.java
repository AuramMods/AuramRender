package art.arcane.auramrender.mixin.performance;

import art.arcane.auramrender.client.performance.FrameActivity;
import net.minecraft.client.Minecraft;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class FrameStartMixin {
    @Inject(method = "runTick", at = @At("HEAD"))
    private void auram$frame(CallbackInfo ci) { FrameActivity.frameStart(); }

    @Inject(method = "close", at = @At("HEAD"))
    private void auram$shutdown(CallbackInfo ci) { FrameActivity.clear(); }

    @WrapOperation(method = "runTick", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/pipeline/RenderTarget;blitToScreen(II)V"), require = 0)
    private void auram$blit(com.mojang.blaze3d.pipeline.RenderTarget target, int width, int height, Operation<Void> original) {
        long start = FrameActivity.start();
        try { original.call(target, width, height); }
        finally { FrameActivity.finish(FrameActivity.Lane.BLIT, start); }
    }

    @WrapOperation(method = "runTick", at = @At(value = "INVOKE",
            target = "Lcom/mojang/blaze3d/systems/RenderSystem;limitDisplayFPS(I)V", remap = false))
    private void auram$pace(int limit, Operation<Void> original) {
        FrameActivity.cap(limit);
        long start = FrameActivity.start();
        try {
            original.call(limit);
        } finally {
            FrameActivity.finish(FrameActivity.Lane.LIMIT, start);
        }
    }
}
