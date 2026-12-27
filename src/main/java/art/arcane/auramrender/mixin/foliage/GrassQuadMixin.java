package art.arcane.auramrender.mixin.foliage;

import art.arcane.auramrender.client.foliage.GrassLighting;
import com.legacy.lucent.core.block_emission.BlockEmissionEngine;
import com.llamalad7.mixinextras.sugar.Local;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

@Mixin(ModelBlockRenderer.class)
abstract class GrassQuadMixin {
    // Observe the actual weighted model and vanilla sample, without rolling
    // the model's RNG again or inferring the light position from its bounds.
    @ModifyArg(method = "renderModelFaceFlat", index = 2, require = 0, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/renderer/LevelRenderer;getLightColor(Lnet/minecraft/world/level/BlockAndTintGetter;Lnet/minecraft/world/level/block/state/BlockState;Lnet/minecraft/core/BlockPos;)I"))
    private BlockPos auram$lightSample(BlockPos sample, @Local(argsOnly = true) VertexConsumer output,
                                       @Local(argsOnly = true) BlockPos plant, @Local BakedQuad quad) {
        if (output instanceof GrassLighting.Writer writer) {
            GrassLighting lighting = writer.auram$tracked();
            if (lighting != null && auram$plainLight(quad)) lighting.recordQuad(plant, sample);
        }
        return sample;
    }

    private static boolean auram$plainLight(BakedQuad quad) {
        int[] vertices = quad.getVertices();
        if (vertices.length != 32 || BlockEmissionEngine.calcLight(0, quad) != 0) return false;
        for (int v = 6; v < 32; v += 8) if (vertices[v] != 0) return false;
        return true;
    }
}
