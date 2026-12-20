package art.arcane.auramrender.mixin.foliage;

import art.arcane.auramrender.client.foliage.FoliageHandoff;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "net.karto.mc2.mc2_interactivefoliage.gpu.GpuFoliageRenderer$Region", remap = false)
abstract class FoliageUploadMixin {
    @WrapOperation(method = "markSectionsReady", require = 0, at = @At(value = "INVOKE", target =
            "Lnet/karto/mc2/mc2_interactivefoliage/gpu/GpuFoliageRenderer;rebuildChunkMesh(Lnet/minecraft/client/Minecraft;III)V"))
    private void auram$handoff(Minecraft client, int sectionX, int sectionY, int sectionZ, Operation<Void> rebuild) {
        FoliageHandoff.rebuildTerrain(sectionX, sectionY, sectionZ,
                () -> rebuild.call(client, sectionX, sectionY, sectionZ));
    }
}
