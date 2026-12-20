package art.arcane.auramrender.mixin.performance;

import art.arcane.auramrender.client.performance.FrameActivity;
import art.arcane.auramrender.client.performance.GpuUsageWindow;
import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.blaze3d.systems.TimerQuery;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import org.objectweb.asm.Opcodes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class DebugGpuMixin {
    @Shadow public ClientLevel level;
    @Shadow private TimerQuery.FrameProfile currentFrameProfile;
    @Shadow private double gpuUtilization;
    @Unique private final GpuUsageWindow auram$usage = new GpuUsageWindow();

    @ModifyExpressionValue(method = "runTick", at = @At(value = "FIELD", opcode = Opcodes.GETFIELD,
            target = "Lnet/minecraft/client/Options;renderDebug:Z"))
    private boolean auram$debugTimer(boolean debug) {
        auram$usage.begin(debug ? level : null, currentFrameProfile);
        return debug && FrameActivity.reserveDebugTimer();
    }

    @Inject(method = "runTick", at = @At(value = "FIELD", opcode = Opcodes.PUTFIELD, ordinal = 1,
            target = "Lnet/minecraft/client/Minecraft;gpuUtilization:D", shift = At.Shift.AFTER))
    private void auram$completedProfile(CallbackInfo ci) {
        auram$usage.record(currentFrameProfile, gpuUtilization, System.nanoTime());
    }

    @ModifyExpressionValue(method = {"runTick", "getGpuUtilization"}, at = @At(value = "FIELD",
            opcode = Opcodes.GETFIELD, target = "Lnet/minecraft/client/Minecraft;gpuUtilization:D"))
    private double auram$debugUsage(double raw) {
        return auram$usage.display(raw, System.nanoTime());
    }
}
