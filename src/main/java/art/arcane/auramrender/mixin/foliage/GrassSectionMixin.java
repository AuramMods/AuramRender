package art.arcane.auramrender.mixin.foliage;

import art.arcane.auramrender.client.foliage.GrassLighting;
import art.arcane.auramrender.client.foliage.GrassRegion;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;

@Pseudo
@Mixin(targets = "net.karto.mc2.mc2_interactivefoliage.gpu.GpuFoliageRenderer$Section", remap = false)
abstract class GrassSectionMixin implements GrassRegion.Mesh {
    @Unique private GrassLighting auram$lighting;

    @Override public GrassLighting auram$lighting() { return auram$lighting; }
    @Override public void auram$lighting(GrassLighting lighting) { auram$lighting = lighting; }
}
