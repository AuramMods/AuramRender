package art.arcane.auramrender.mixin.derenderpatcher;

import art.arcane.auramrender.draconic.client.DraconicRenderTypes;
import net.irisshaders.iris.pipeline.PipelineManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(value = PipelineManager.class, remap = false)
abstract class PipelineReloadMixin {
    @Inject(method = "destroyPipeline", at = @At("HEAD"))
    private void auram$clearRenderTypes(CallbackInfo ci) {
        DraconicRenderTypes.clear();
    }
}
