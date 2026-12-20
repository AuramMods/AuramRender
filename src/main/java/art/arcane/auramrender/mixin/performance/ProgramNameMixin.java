package art.arcane.auramrender.mixin.performance;

import art.arcane.auramrender.client.performance.FrameActivity;
import org.spongepowered.asm.mixin.Pseudo;
import net.irisshaders.iris.gl.shader.GlShader;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "net.irisshaders.iris.gl.shader.ProgramCreator", remap = false)
abstract class ProgramNameMixin {
    @Inject(method = "create", at = @At("RETURN"), require = 0)
    private static void auram$name(String name, GlShader[] shaders, CallbackInfoReturnable<Integer> ci) {
        FrameActivity.program(ci.getReturnValueI(), name);
    }
}
