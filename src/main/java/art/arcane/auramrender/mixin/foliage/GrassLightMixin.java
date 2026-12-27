package art.arcane.auramrender.mixin.foliage;

import art.arcane.auramrender.client.foliage.GrassLighting;
import art.arcane.auramrender.client.foliage.GrassRegion;
import com.legacy.lucent.core.block_emission.BlockEmissionEngine;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import it.unimi.dsi.fastutil.longs.Long2ObjectOpenHashMap;
import net.karto.mc2.mc2_interactivefoliage.gpu.GpuFoliageRenderer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Coerce;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.nio.ByteBuffer;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Set;

@Pseudo
@Mixin(targets = "net.karto.mc2.mc2_interactivefoliage.gpu.GpuFoliageRenderer", remap = false)
abstract class GrassLightMixin {
    @Shadow @Final private static Map<Long, ?> REGIONS;
    @Shadow @Final private static Long2ObjectOpenHashMap<Object> PLOT_OWNERS;
    @Shadow @Final private static Set<Long> DIRTY;
    @Shadow private static ByteBuffer weightScratch;
    @Shadow private static long regionKeyOf(long key) { throw new AssertionError(); }
    @Shadow private static int slotOf(long key) { throw new AssertionError(); }
    @Shadow private static VertexFormat regionFormat() { throw new AssertionError(); }

    @Unique private static final Map<BakedModel, Boolean> auram$crossModels = new IdentityHashMap<>();
    @Unique private static boolean auram$unsupported;
    @Unique private static GrassLighting auram$building;
    @Unique private static GrassRegion auram$region;

    @Inject(method = "meshSection", at = @At("HEAD"))
    private static void auram$start(Minecraft mc, ClientLevel level, long key, CallbackInfo ci) {
        auram$building = PLOT_OWNERS.containsKey(key) ? null : new GrassLighting();
    }

    @Inject(method = "tesselate", at = @At("HEAD"))
    private static void auram$plant(ClientLevel level, BakedModel model, BlockState state, BlockPos pos, PoseStack pose,
                                    VertexConsumer output, RandomSource random, boolean cull, CallbackInfo ci) {
        if (auram$building == null) return;
        if (!(state.is(Blocks.GRASS) || state.is(Blocks.TALL_GRASS) || state.is(Blocks.FERN) || state.is(Blocks.LARGE_FERN))
                || !auram$crossModels.computeIfAbsent(model, m -> auram$flatCross(m, state))
                || !auram$building.record(pos, weightScratch.position() / 8)) auram$building = null;
    }

    // A vanilla cross has four unculled, vertical quads. All sixteen vertices
    // use the light at the plant itself. Reject AO, emissive and custom shapes.
    @Unique
    private static boolean auram$flatCross(BakedModel model, BlockState state) {
        if (model.useAmbientOcclusion(state, null)) return false;
        var quads = model.getQuads(state, null, RandomSource.create(0));
        if (quads.size() != 4) return false;
        for (var quad : quads) {
            int[] vertices = quad.getVertices();
            if (vertices.length != 32 || quad.isShade() || !quad.getDirection().getAxis().isHorizontal()
                    || BlockEmissionEngine.calcLight(0, quad) != 0) return false;
            for (int v = 0; v < 32; v += 8) {
                float x = Float.intBitsToFloat(vertices[v]);
                float z = Float.intBitsToFloat(vertices[v + 2]);
                if (!(x > 0 && x < 1 && z > 0 && z < 1) || vertices[v + 6] != 0) return false;
            }
        }
        return true;
    }

    @Inject(method = "putSection", at = @At("HEAD"))
    private static void auram$attach(long key, @Coerce Object section, CallbackInfo ci) {
        if (auram$building != null && auram$building.complete(weightScratch.remaining() / 8)) {
            ((GrassRegion.Mesh) section).auram$lighting(auram$building);
        }
        auram$building = null;
    }

    @Inject(method = "discardAll", at = @At("HEAD"))
    private static void auram$reset(CallbackInfo ci) {
        GrassLighting.clear();
        auram$crossModels.clear();
        auram$building = null;
    }

    @Inject(method = "buildNearest", at = @At("HEAD"))
    private static void auram$relight(CallbackInfo ci) {
        GrassLighting.drain(GrassLightMixin::auram$refresh);
    }

    @Unique
    private static void auram$refresh(long key) {
        // Never consume a real geometry, biome, shelter, or vanilla light update.
        if (DIRTY.contains(key)) return;
        Object region = REGIONS.get(regionKeyOf(key));
        if (!auram$unsupported && region != null && !PLOT_OWNERS.containsKey(key)) {
            try {
                if (auram$region == null) auram$region = new GrassRegion(region.getClass());
                VertexFormat format = regionFormat();
                int index = format.getElements().indexOf(DefaultVertexFormat.ELEMENT_UV2);
                if (index >= 0 && auram$region.relight(Minecraft.getInstance().level, region, slotOf(key),
                        format.getOffset(index))) return;
            } catch (ReflectiveOperationException | ClassCastException ex) {
                auram$unsupported = true;
                com.mojang.logging.LogUtils.getLogger().warn("Falling back to MC2 light rebuilds", ex);
            }
        }
        int x = SectionPos.x(key), y = SectionPos.y(key), z = SectionPos.z(key);
        GpuFoliageRenderer.onSectionAsked(x, y, z);
        GpuFoliageRenderer.onLightChanged(x, y, z);
    }
}
