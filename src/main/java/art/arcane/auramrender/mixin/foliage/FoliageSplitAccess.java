package art.arcane.auramrender.mixin.foliage;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Pseudo
@Mixin(targets = "net.karto.mc2.mc2_interactivefoliage.gpu.GpuFoliageSplit", remap = false)
public interface FoliageSplitAccess {
    @Invoker("isNear")
    static boolean auram$isNear(int x, int z) { throw new AssertionError(); }

    @Invoker("isGpuReady")
    static boolean auram$isGpuReady(long key) { throw new AssertionError(); }

    // chunkMeshLeftFoliage also accepts sections in the middle of handing back to terrain.
    @Accessor("MESHED_WITHOUT_FOLIAGE")
    static LongOpenHashSet auram$meshedWithoutFoliage() { throw new AssertionError(); }
}
