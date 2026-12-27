package art.arcane.auramrender.mixin.foliage;

import art.arcane.auramrender.client.foliage.GrassLighting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;

@Pseudo
@Mixin(targets = "net.karto.mc2.mc2_interactivefoliage.gpu.GpuFoliageRenderer$FoliageVertexWriter", remap = false)
abstract class GrassWriterMixin implements GrassLighting.Writer {
    @Shadow boolean fullBright;
    @Unique private GrassLighting auram$tracked;

    @Override public void auram$track(GrassLighting lighting) { auram$tracked = lighting; }
    @Override public GrassLighting auram$tracked() { return fullBright ? null : auram$tracked; }
}
