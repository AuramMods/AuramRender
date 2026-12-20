package art.arcane.auramrender.mixin.performance;

import art.arcane.auramrender.client.performance.ActivityHud;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(KeyboardHandler.class)
abstract class FrameKeyMixin {
    @org.spongepowered.asm.mixin.Unique private boolean auram$repeat;
    @Inject(method = "keyPress", at = @At("HEAD"))
    private void auram$keyAction(long window, int key, int scan, int action, int modifiers, CallbackInfo ci) {
        auram$repeat = action == GLFW.GLFW_REPEAT;
    }
    @Inject(method = "handleDebugKeys", at = @At("HEAD"), cancellable = true)
    private void auram$toggle(int key, CallbackInfoReturnable<Boolean> ci) {
        if (Minecraft.getInstance().screen == null && ActivityHud.key(key, auram$repeat)) {
            ci.setReturnValue(true);
        }
    }
}
