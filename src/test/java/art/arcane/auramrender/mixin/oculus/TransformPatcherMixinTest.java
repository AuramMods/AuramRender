package art.arcane.auramrender.mixin.oculus;

import net.irisshaders.iris.gl.blending.AlphaTest;
import net.irisshaders.iris.gl.blending.AlphaTestFunction;
import net.irisshaders.iris.gl.blending.AlphaTests;
import net.irisshaders.iris.pipeline.transform.Patch;
import net.irisshaders.iris.pipeline.transform.PatchShaderType;
import net.irisshaders.iris.pipeline.transform.parameter.ComputeParameters;
import net.irisshaders.iris.pipeline.transform.parameter.Parameters;
import net.irisshaders.iris.pipeline.transform.parameter.SodiumParameters;
import net.irisshaders.iris.pipeline.transform.parameter.TextureStageParameters;
import net.irisshaders.iris.pipeline.transform.parameter.VanillaParameters;
import net.irisshaders.iris.shaderpack.texture.TextureStage;
import org.junit.Test;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.Map;

import static org.junit.Assert.*;

public class TransformPatcherMixinTest {
    private static VanillaParameters vanilla(AlphaTest alpha) {
        return new VanillaParameters(Patch.VANILLA, null, alpha, false, true, null, false, false);
    }

    private static Object key(Parameters parameters, String source) throws Exception {
        Class<?> key = Class.forName("net.irisshaders.iris.pipeline.transform.TransformPatcher$CacheKey");
        var constructor = key.getDeclaredConstructor(Parameters.class, String.class, String.class, String.class,
                String.class, String.class);
        constructor.setAccessible(true);
        return constructor.newInstance(parameters, "vertex", null, null, null, source);
    }

    private static void finish(Parameters parameters) throws Exception {
        var hook = TransformPatcherMixin.class.getDeclaredMethod("auram$restoreCacheKey", String.class, Map.class,
                Parameters.class, CallbackInfoReturnable.class);
        hook.setAccessible(true);
        hook.invoke(null, "program", Map.of(), parameters, null);
    }

    @Test
    public void repeatedProgramHitsButNewSourceOrAlphaMisses() throws Exception {
        var first = vanilla(AlphaTest.ALWAYS);
        Object original = key(first, "fragment");
        var lookup = key(vanilla(AlphaTest.ALWAYS), "fragment");
        first.type = PatchShaderType.FRAGMENT;
        assertNotEquals(lookup, original);
        finish(first);
        var cache = new java.util.HashMap<>();
        cache.put(original, "transformed");
        assertEquals("transformed", cache.get(lookup));
        assertNull(cache.get(key(vanilla(AlphaTest.ALWAYS), "other")));
        assertNull(cache.get(key(vanilla(AlphaTests.NON_ZERO_ALPHA), "fragment")));
    }

    @Test
    public void compositeAndComputeKeepTheirTextureStage() throws Exception {
        var composite = new TextureStageParameters(Patch.COMPOSITE, TextureStage.PREPARE, null);
        composite.type = PatchShaderType.FRAGMENT;
        finish(composite);
        assertEquals(new TextureStageParameters(Patch.COMPOSITE, TextureStage.PREPARE, null), composite);
        assertNotEquals(new TextureStageParameters(Patch.COMPOSITE, TextureStage.DEFERRED, null), composite);
        var compute = new ComputeParameters(Patch.COMPUTE, TextureStage.BEGIN, null);
        compute.type = PatchShaderType.COMPUTE;
        finish(compute);
        assertEquals(new ComputeParameters(Patch.COMPUTE, TextureStage.BEGIN, null), compute);
    }

    @Test
    public void leavesUnkeyedTransformInputsOnTheOriginalPath() throws Exception {
        var never = new AlphaTest(AlphaTestFunction.NEVER, 0);
        assertEquals(never, AlphaTests.VERTEX_ALPHA);
        for (Parameters parameters : new Parameters[]{vanilla(never), vanilla(AlphaTests.VERTEX_ALPHA),
                new SodiumParameters(Patch.SODIUM, null, AlphaTest.ALWAYS, null)}) {
            parameters.type = PatchShaderType.FRAGMENT;
            finish(parameters);
            assertEquals(PatchShaderType.FRAGMENT, parameters.type);
        }
    }
}
