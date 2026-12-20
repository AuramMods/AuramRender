package art.arcane.auramrender.mixin.performance;

import art.arcane.auramrender.client.performance.FrameActivity;
import com.llamalad7.mixinextras.sugar.Share;
import com.llamalad7.mixinextras.sugar.ref.LocalLongRef;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "me.cortex.voxy.client.core.rendering.LodTargetPlan", remap = false)
abstract class PlannerTimeMixin {
    @Inject(method = "unorderedStage", at = @At("RETURN"), require = 0)
    private void auram$stage(CallbackInfoReturnable<java.util.List<?>> ci) {
        if (ci.getReturnValue() != null) FrameActivity.targets(ci.getReturnValue().size());
    }

    private static final String SELECT = "select(Lme/cortex/voxy/client/core/rendering/LodDemandSet;"
            + "Ljava/util/function/BooleanSupplier;Lme/cortex/voxy/client/core/rendering/LodTargetPlan$FrustumRejections;)"
            + "Lme/cortex/voxy/client/core/rendering/LodTargetPlan;";

    @Inject(method = SELECT, at = @At("HEAD"), require = 0)
    private static void auram$begin(CallbackInfoReturnable<?> ci, @Share("plan") LocalLongRef start) {
        start.set(FrameActivity.backgroundStart());
    }

    @Inject(method = SELECT, at = @At("RETURN"), require = 0)
    private static void auram$end(CallbackInfoReturnable<?> ci, @Share("plan") LocalLongRef start) {
        FrameActivity.backgroundEnd(FrameActivity.Lane.SELECT, start.get());
    }
}

@Pseudo
@Mixin(targets = "me.cortex.voxy.client.core.rendering.section.geometry.BasicSectionGeometryData", remap = false)
abstract class ResidentTimeMixin {
    @Inject(method = "getSectionCount", at = @At("RETURN"), require = 0)
    private void auram$count(CallbackInfoReturnable<Integer> ci) { FrameActivity.resident(ci.getReturnValueI()); }
}

@Pseudo
@Mixin(targets = "me.cortex.voxy.client.core.rendering.building.RenderGenerationService", remap = false)
abstract class MeshTimeMixin {
    @Inject(method = "processJob", at = @At("HEAD"), require = 0)
    private void auram$begin(CallbackInfo ci, @Share("mesh") LocalLongRef start) {
        start.set(FrameActivity.backgroundStart());
    }

    @Inject(method = "processJob", at = @At("RETURN"), require = 0)
    private void auram$end(CallbackInfo ci, @Share("mesh") LocalLongRef start) {
        FrameActivity.backgroundEnd(FrameActivity.Lane.MESH, start.get());
    }
}
