package art.arcane.auramrender.mixin.performance;

import art.arcane.auramrender.client.performance.FrameActivity;
import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(GameRenderer.class)
abstract class WorldTimeMixin {
    @Unique private long auram$gameStart;

    @Inject(method = "render", at = @At("HEAD"))
    private void auram$gameBegin(CallbackInfo ci) { auram$gameStart = FrameActivity.start(); }

    @Inject(method = "render", at = @At("RETURN"))
    private void auram$gameEnd(CallbackInfo ci) { FrameActivity.finish(FrameActivity.Lane.GAME, auram$gameStart); }

    @Unique private long auram$renderLevelStart;

    @Inject(method = "renderLevel", at = @At("HEAD"))
    private void auram$renderLevelBegin(CallbackInfo ci) {
        FrameActivity.dimensions();
        auram$renderLevelStart = FrameActivity.start();
    }

    @Inject(method = "renderLevel", at = @At("RETURN"))
    private void auram$renderLevelEnd(CallbackInfo ci) {
        FrameActivity.finish(FrameActivity.Lane.WORLD, auram$renderLevelStart);
    }
}
