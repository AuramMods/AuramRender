package art.arcane.auramrender.mixin.oculus;

import net.irisshaders.iris.Iris;
import net.irisshaders.iris.gl.blending.AlphaTests;
import net.irisshaders.iris.pipeline.transform.Patch;
import net.irisshaders.iris.pipeline.transform.PatchShaderType;
import net.irisshaders.iris.pipeline.transform.TransformPatcher;
import net.irisshaders.iris.pipeline.transform.parameter.Parameters;
import net.irisshaders.iris.shaderpack.ShaderPack;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.lang.ref.WeakReference;
import java.util.Map;

@Mixin(value = TransformPatcher.class, remap = false)
abstract class TransformPatcherMixin {
    @Shadow @Final private static Map<?, ?> cache;
    @Unique private static WeakReference<ShaderPack> auram$pack = new WeakReference<>(null);
    @Unique private static boolean auram$debug;

    @Inject(method = {"transform", "transformCompute"}, at = @At("HEAD"))
    private static void auram$checkPack(CallbackInfoReturnable<?> callback) {
        ShaderPack pack = Iris.getCurrentPack().orElse(null);
        boolean debug = Iris.getIrisConfig().areDebugOptionsEnabled();
        if (!auram$pack.refersTo(pack) || auram$debug != debug) {
            cache.clear();
            auram$pack = new WeakReference<>(pack);
            auram$debug = debug;
        }
    }

    @Inject(method = "transformInternal", at = @At("RETURN"))
    private static void auram$restoreCacheKey(String name, Map<PatchShaderType, String> inputs, Parameters parameters,
                                              CallbackInfoReturnable<?> callback) {
        if (parameters.patch == Patch.COMPOSITE || parameters.patch == Patch.COMPUTE
                || parameters.patch == Patch.VANILLA && !AlphaTests.VERTEX_ALPHA.equals(parameters.getAlphaTest())) {
            parameters.type = null;
        }
    }
}
