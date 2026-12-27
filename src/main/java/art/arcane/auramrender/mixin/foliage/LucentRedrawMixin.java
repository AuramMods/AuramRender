package art.arcane.auramrender.mixin.foliage;

import art.arcane.auramrender.client.foliage.GrassLighting;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.core.SectionPos;
import net.minecraftforge.fml.ModList;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

@Pseudo
@Mixin(targets = "com.legacy.lucent.core.LucentClient", remap = false)
abstract class LucentRedrawMixin {
    // AsyncParticles queues the nested four-argument setSectionDirty on the
    // client thread. Move the outer renderer call there with its light context
    // intact. Lucent's plugin notifications stay on their original thread.
    @WrapOperation(method = "setDirty", remap = false, at = @At(value = "INVOKE", remap = true,
            target = "Lnet/minecraft/client/renderer/LevelRenderer;setSectionDirty(III)V"))
    private static void auram$lightOnly(LevelRenderer renderer, int x, int y, int z, Operation<Void> original) {
        Minecraft client = Minecraft.getInstance();
        long key = SectionPos.asLong(x, y, z);
        Runnable redraw = () -> original.call(renderer, x, y, z);
        if (!client.isSameThread() && ModList.get().isLoaded("asyncparticles")) {
            var level = client.level;
            GrassLighting.enqueueLucent(client, key, () -> {
                if (level != null && level == client.level) redraw.run();
            });
        } else {
            GrassLighting.fromLucent(key, redraw);
        }
    }
}
