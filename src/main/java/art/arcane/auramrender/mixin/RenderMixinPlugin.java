package art.arcane.auramrender.mixin;

import art.arcane.auramrender.compat.darkmode.OverlayCallerTransform;
import art.arcane.auramrender.compat.lucent.VisibilityOrder;
import com.bawnorton.mixinsquared.adjuster.MixinAnnotationAdjusterRegistrar;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.loading.FMLLoader;
import net.minecraftforge.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;
import org.spongepowered.asm.service.MixinService;

import java.io.IOException;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

public final class RenderMixinPlugin implements IMixinConfigPlugin {
    private static final String PACING_MIXIN = "art.arcane.auramrender.mixin.performance.PacingMixin";
    private static final String IXERIS = "ixeris";

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        return shouldApplyMixin(targetClassName, mixinClassName, RenderMixinPlugin::isModLoaded);
    }

    static boolean shouldApplyMixin(String targetClassName, String mixinClassName, Predicate<String> modLoaded) {
        if (mixinClassName.endsWith(".LucentRedrawMixin") || mixinClassName.endsWith(".GrassSectionMixin")
                || mixinClassName.endsWith(".GrassQuadMixin") || mixinClassName.endsWith(".GrassWriterMixin")
                || mixinClassName.endsWith(".GrassLightMixin")) {
            return modLoaded.test("mc2_interactivefoliage") && modLoaded.test("lucent");
        }
        if (mixinClassName.equals("art.arcane.auramrender.mixin.foliage.SwayRedrawMixin")
                || mixinClassName.equals("art.arcane.auramrender.mixin.foliage.FoliageSplitAccess")) {
            return modLoaded.test("mc2_interactivefoliage") && modLoaded.test("sway");
        }
        if (mixinClassName.equals(PACING_MIXIN) && modLoaded.test(IXERIS)) {
            // Ixeris rewrites limitDisplayFPS before this hook is applied, so the wait
            // injection cannot find its GLFW call and turns the client startup fatal.
            return false;
        }
        if (mixinClassName.equals("art.arcane.auramrender.mixin.clientmodel.StaticElementsMixin")
                || mixinClassName.equals("art.arcane.auramrender.mixin.clientmodel.StaticFaceBakeryMixin")) {
            String mode = System.getProperty("auram.staticModelCache", "off");
            return mode.equals("on") || mode.equals("verify");
        }
        String optionalTarget = optionalTarget(mixinClassName);
        if (optionalTarget == null) return true;
        try {
            var provider = MixinService.getService().getBytecodeProvider();
            if (mixinClassName.equals("art.arcane.auramrender.mixin.fbp.MultipartParticlesMixin")) {
                provider.getClassNode("codechicken.multipart.block.BlockMultipart");
            }
            if (mixinClassName.equals("art.arcane.auramrender.mixin.thaumaturge.FluxRiftRendererMixin")
                    || mixinClassName.equals("art.arcane.auramrender.mixin.thaumaturge.EldritchObeliskRendererMixin")) {
                provider.getClassNode("net.irisshaders.iris.api.v0.IrisApi");
            }
            provider.getClassNode(optionalTarget);
            return true;
        } catch (ClassNotFoundException missing) {
            return false;
        } catch (IOException error) {
            throw new IllegalStateException("Cannot read " + optionalTarget, error);
        }
    }

    // Mixins are chosen before Forge builds its ModList. Which mods were found is already known here.
    private static boolean isModLoaded(String modId) { return LoadingModList.get().getModFileById(modId) != null; }

    private static String optionalTarget(String mixinClassName) {
        if (mixinClassName.startsWith("art.arcane.auramrender.mixin.darkmode.")) return "com.buuz135.darkmodeeverywhere.ClassUtil";
        if (mixinClassName.endsWith(".ShoulderSwayMixin")) return "com.github.exopandora.shouldersurfing.api.client.Perspective";
        if (mixinClassName.endsWith(".ProjectRedGripMixin")) return "de.bene2212.holdmyitems.Holdmyitems";
        if (mixinClassName.startsWith("art.arcane.auramrender.mixin.lodestone.")) return "team.lodestar.lodestone.handlers.RenderHandler";
        if (mixinClassName.equals("art.arcane.auramrender.mixin.lantern.WorldSliceMixin")) return "dev.rilith.swinginglanterns.client.util.ClientLanternChainHelper";
        if (mixinClassName.startsWith("art.arcane.auramrender.mixin.itemparticles.")) return "net.lopymine.itp.family.generation.batch.ItemRenderBatcher";
        if (mixinClassName.endsWith(".EmberDepthMixin") || mixinClassName.endsWith(".ParticleQueues")) {
            return "com.rekindled.embers.EmbersClientEvents";
        }
        if (mixinClassName.endsWith(".DeferTitleShaderPipelineMixin")) {
            return "net.irisshaders.iris.Iris";
        }
        if (mixinClassName.startsWith("art.arcane.auramrender.mixin.derenderpatcher.BlissTool")
                || mixinClassName.equals("art.arcane.auramrender.mixin.derenderpatcher.BufferClassificationMixin")
                || mixinClassName.equals("art.arcane.auramrender.mixin.derenderpatcher.PipelineReloadMixin")
                || mixinClassName.equals("art.arcane.auramrender.mixin.derenderpatcher.ShaderCompatAccess")) {
            return "com.derenderpatcher.compat.ShaderCompat";
        }
        if (mixinClassName.equals("art.arcane.auramrender.mixin.thaumaturge.FluxRiftRendererMixin")) {
            return "com.leclowndu93150.thaumaturge.client.entity.FluxRiftRenderer";
        }
        if (mixinClassName.equals("art.arcane.auramrender.mixin.thaumaturge.EldritchObeliskRendererMixin")) {
            return "com.leclowndu93150.thaumaturge.client.render.blockentity.EldritchObeliskRenderer";
        }
        return switch (mixinClassName) {
            case "art.arcane.auramrender.mixin.foliage.BiomeRefreshMixin" ->
                    "net.karto.mc2.mc2_interactivefoliage.gpu.GpuFoliageRenderer";
            case "art.arcane.auramrender.mixin.oculus.TransformPatcherMixin" ->
                    "net.irisshaders.iris.pipeline.transform.TransformPatcher";
            case "art.arcane.auramrender.mixin.mekanism.EnergyCubeShadowMixin" ->
                    "mekanism.client.render.tileentity.RenderEnergyCube";
            case "art.arcane.auramrender.mixin.plantwind.OculusPlantMaterialMixin" -> "net.irisshaders.iris.shaderpack.materialmap.BlockMaterialMapping";
            case "art.arcane.auramrender.mixin.botania.ManaPoolRendererMixin" -> "net.irisshaders.iris.api.v0.IrisApi";
            case "art.arcane.auramrender.mixin.smartparticles.SelectionHeapMixin" -> "sp.mixin.ParticleManagerMixin";
            case "art.arcane.auramrender.mixin.fbp.BreakParticlesMixin",
                    "art.arcane.auramrender.mixin.fbp.MultipartParticlesMixin" -> "hantonik.fbp.mixin.MixinParticleEngine";
            case "art.arcane.auramrender.mixin.inventoryparticles.ClickParticlesMixin",
                    "art.arcane.auramrender.mixin.inventoryparticles.CreativeSlotWrapperAccess" ->
                    "net.lopymine.ip.mixin.ScreenHandlerMixin";
            default -> null;
        };
    }

    @Override
    public void onLoad(String mixinPackage) {
        if (FMLLoader.getDist() == Dist.CLIENT) {
            // Keep Swinging Lanterns' mixin application audit; replace only its two terrain callbacks.
            MixinAnnotationAdjusterRegistrar.register((targets, mixin, method, annotation) ->
                    mixin.equals("dev.rilith.swinginglanterns.mixin.client.sodium.SodiumWorldSliceMixin")
                            && method.name.equals("swinginglanterns$hideChain")
                            && annotation.desc.equals("Lorg/spongepowered/asm/mixin/injection/Inject;") ? null : annotation);
        }
    }

    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) { }
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) { }

    @Override
    public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {
        if (mixinClassName.equals("art.arcane.auramrender.mixin.lucent.VisibilityOrderMixin")) {
            VisibilityOrder.apply(targetClass);
        } else if (mixinClassName.equals("art.arcane.auramrender.mixin.darkmode.OverlayWindowMixin")) {
            OverlayCallerTransform.markWindow(targetClass);
        } else if (mixinClassName.equals("art.arcane.auramrender.mixin.darkmode.ShaderInvocationMixin")) {
            OverlayCallerTransform.markInvocations(targetClass);
        } else if (mixinClassName.equals("art.arcane.auramrender.mixin.darkmode.CallerNameMixin")) {
            OverlayCallerTransform.shortcutLookup(targetClass);
        }
    }
}
