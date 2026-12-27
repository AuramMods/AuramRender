package art.arcane.auramrender.mixin.foliage;

import art.arcane.auramrender.client.foliage.FoliageHandoff;
import art.arcane.auramrender.client.foliage.GrassLighting;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

@Pseudo
@Mixin(targets = "net.karto.mc2.mc2_interactivefoliage.gpu.GpuFoliageRenderer", remap = false)
abstract class FoliageDirtySectionsMixin {
    @Shadow @Final @Mutable private static Set<Long> DIRTY;
    @Shadow private static boolean active;

    @Inject(method = {"onSectionAsked(III)V", "onLightChanged(III)V"}, at = @At("HEAD"), cancellable = true, require = 0)
    private static void auram$ignoreUploadEcho(int sectionX, int sectionY, int sectionZ, CallbackInfo callback) {
        if (FoliageHandoff.isEcho(sectionX, sectionY, sectionZ) || active && GrassLighting.defer(sectionX, sectionY, sectionZ)) callback.cancel();
    }

    @Inject(method = "<clinit>", at = @At("TAIL"))
    private static void auram$allowUpdatesDuringSectionScans(CallbackInfo callback) {
        Set<Long> sections = ConcurrentHashMap.newKeySet();
        sections.addAll(DIRTY);
        DIRTY = sections;
    }
}
