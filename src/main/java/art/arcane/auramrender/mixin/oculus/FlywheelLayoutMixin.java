package art.arcane.auramrender.mixin.oculus;

import com.google.common.collect.ImmutableList;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.renderer.ShaderInstance;
import org.lwjgl.opengl.GL11C;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(ShaderInstance.class)
abstract class FlywheelLayoutMixin {
    @Shadow public abstract String getName();

    @ModifyExpressionValue(method = "<init>(Lnet/minecraft/server/packs/resources/ResourceProvider;Lnet/minecraft/resources/ResourceLocation;Lcom/mojang/blaze3d/vertex/VertexFormat;)V",
            at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/VertexFormat;getElementAttributeNames()Lcom/google/common/collect/ImmutableList;"))
    private ImmutableList<String> auram$useFlywheelLocations(ImmutableList<String> attributes) {
        String name = getName();
        if (!name.startsWith("shadow_flw_pipeline/iris_instancing/")
                && !name.startsWith("gbuffers_flw_pipeline/iris_instancing/")) return attributes;
        return GL11C.glGetString(GL11C.GL_VERSION).contains("(gla ") ? ImmutableList.of() : attributes;
    }
}
