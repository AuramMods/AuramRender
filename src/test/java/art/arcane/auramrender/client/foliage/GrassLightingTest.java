package art.arcane.auramrender.client.foliage;

import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import org.junit.Test;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.concurrent.CompletableFuture;

import static org.junit.Assert.*;

public class GrassLightingTest {
    @Test
    public void coalescesOnlyLucentCallbacksForTheRightSectionAndThread() {
        GrassLighting.clear();
        long key = SectionPos.asLong(2, -4, 5);
        assertThrows(IllegalStateException.class, () -> GrassLighting.fromLucent(key, () -> {
            assertTrue(GrassLighting.defer(2, -4, 5));
            assertTrue(GrassLighting.defer(2, -4, 5));
            assertFalse(GrassLighting.defer(2, -3, 5));
            assertFalse(CompletableFuture.supplyAsync(() -> GrassLighting.defer(2, -4, 5)).join());
            throw new IllegalStateException();
        }));
        assertFalse(GrassLighting.defer(2, -4, 5));
        var seen = new ArrayList<Long>();
        GrassLighting.drain(seen::add);
        assertEquals(java.util.List.of(key), seen);
    }

    @Test
    public void queuedRendererCallRetainsOnlyItsOwnSectionContext() {
        GrassLighting.clear();
        var tasks = new ArrayList<Runnable>();
        long key = SectionPos.asLong(5, 3, -4);
        CompletableFuture.runAsync(() -> GrassLighting.enqueueLucent(tasks::add, key, () -> {
            assertTrue(GrassLighting.defer(5, 3, -4));
            assertFalse(GrassLighting.defer(5, 3, -3));
            assertTrue(GrassLighting.defer(5, 3, -4));
        })).join();
        assertFalse(GrassLighting.defer(5, 3, -4));
        tasks.get(0).run();
        assertFalse(GrassLighting.defer(5, 3, -4));
        var seen = new ArrayList<Long>();
        GrassLighting.drain(seen::add);
        assertEquals(java.util.List.of(key), seen);
    }

    @Test
    public void rejectsPartialOrExtraGeometry() {
        var mesh = new GrassLighting();
        assertFalse(mesh.complete(0));
        for (int i = 0; i < 4; i++) mesh.recordQuad(BlockPos.ZERO, BlockPos.ZERO);
        assertTrue(mesh.complete(16));
        assertFalse(mesh.complete(12));
        assertFalse(mesh.complete(20));
    }

    @Test
    public void usesThePlantStateEvenWhenAQuadSamplesAcrossASectionBoundary() {
        var mesh = new GrassLighting();
        var top = new BlockPos(-1, 79, 2);
        mesh.recordQuad(top, top);
        mesh.recordQuad(top, top.above());
        mesh.recordQuad(top, top);
        var data = ByteBuffer.allocate(12 * 40);
        assertTrue(mesh.update(data, 40, 24, (plant, sample) -> {
            assertEquals(top, plant);
            return sample.equals(top) ? 64 : 128;
        }));
        for (int v = 0; v < 12; v++) assertEquals(v / 4 == 1 ? 128 : 64, data.getInt(v * 40 + 24));
    }

    @Test
    public void updatesOnlyLightBytesAndRestoresEachHalfIndependently() {
        var mesh = new GrassLighting();
        var lower = new BlockPos(-11, 64, -4);
        for (int i = 0; i < 12; i++) mesh.recordQuad(lower, lower);
        for (int i = 0; i < 20; i++) mesh.recordQuad(lower.above(), lower.above());
        assertTrue(mesh.complete(128));
        for (int stride : new int[]{40, 60}) {
            var data = ByteBuffer.allocate(128 * stride).order(ByteOrder.nativeOrder());
            var expected = ByteBuffer.allocate(data.capacity()).order(ByteOrder.nativeOrder());
            for (int i = 0; i < 128; i++) expected.putInt(i * stride + 24, i < 48 ? 0xF00080 : 0xF00060);
            assertTrue(mesh.update(data, stride, 24, (plant, p) -> p.equals(lower) ? 0xF00080 : 0xF00060));
            assertEquals(expected, data);
            var samples = new ArrayList<BlockPos>();
            assertFalse(mesh.update(data, stride, 24, (plant, p) -> {
                samples.add(p.immutable());
                return p.equals(lower) ? 0xF00080 : 0xF00060;
            }));
            assertEquals(java.util.List.of(lower, lower.above()), samples);
            assertTrue(mesh.update(data, stride, 24, (plant, p) -> 0));
            assertEquals(ByteBuffer.allocate(data.capacity()), data);
        }
    }
}
