package art.arcane.auramrender.mixin.foliage;

import art.arcane.auramrender.client.foliage.FoliageHandoff;
import net.karto.mc2.mc2_interactivefoliage.gpu.GpuFoliageSplit;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Pseudo
@Mixin(targets = "com.github.razorplay01.sway.client.SwayEngine", remap = false)
abstract class SwayRedrawMixin {
    // Sway 2.4.5 mark only sends an identical-state blockChanged. MC2 reads the
    // force map directly, including decay. Never intercept actual world updates.
    @Inject(method = "mark(Lnet/minecraft/client/Minecraft;Lnet/minecraft/client/multiplayer/ClientLevel;Lnet/minecraft/core/BlockPos;)V",
            at = @At("HEAD"), cancellable = true, require = 0)
    private static void auram$skipGpuRedraw(Minecraft client, ClientLevel level, BlockPos pos, CallbackInfo callback) {
        if (level == null || client.level != level || !client.isSameThread()) return;
        long key = SectionPos.asLong(pos);
        if (FoliageHandoff.ownsContact(key, FoliageSplitAccess.auram$isNear(SectionPos.x(key), SectionPos.z(key)),
                FoliageSplitAccess.auram$isGpuReady(key), FoliageSplitAccess.auram$meshedWithoutFoliage())
                && GpuFoliageSplit.isFoliageAt(level, pos, level.getBlockState(pos))) {
            callback.cancel();
        }
    }
}
