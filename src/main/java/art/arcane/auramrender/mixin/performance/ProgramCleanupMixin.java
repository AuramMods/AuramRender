package art.arcane.auramrender.mixin.performance;

import art.arcane.auramrender.client.performance.FrameActivity;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = {"net.irisshaders.iris.gl.program.Program", "net.irisshaders.iris.gl.program.ComputeProgram"}, remap = false)
abstract class ProgramCleanupMixin {
    private static final String PROGRAM = "Lnet/irisshaders/iris/gl/program/Program;getGlId()I";
    private static final String COMPUTE = "Lnet/irisshaders/iris/gl/program/ComputeProgram;getGlId()I";

    @ModifyExpressionValue(method = "use", at = {@At(value = "INVOKE", target = PROGRAM),
            @At(value = "INVOKE", target = COMPUTE)}, require = 0)
    private int auram$use(int id) {
        FrameActivity.use(id);
        return id;
    }

    @ModifyExpressionValue(method = "destroyInternal", at = {@At(value = "INVOKE", target = PROGRAM),
            @At(value = "INVOKE", target = COMPUTE)}, require = 0)
    private int auram$forget(int id) {
        FrameActivity.forget(id);
        return id;
    }
}
