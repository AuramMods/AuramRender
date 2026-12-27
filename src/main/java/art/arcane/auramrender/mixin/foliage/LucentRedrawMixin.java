package art.arcane.auramrender.mixin.foliage;

import art.arcane.auramrender.client.foliage.GrassLighting;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.core.SectionPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;

@Pseudo
@Mixin(targets = "com.legacy.lucent.core.LucentClient", remap = false)
abstract class LucentRedrawMixin {
    @WrapMethod(method = "setDirty")
    private static void auram$lightOnly(SectionPos section, Operation<Void> original) {
        GrassLighting.fromLucent(section.asLong(), () -> original.call(section));
    }
}
