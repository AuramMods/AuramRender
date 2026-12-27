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
    public void rejectsPartialOrExtraGeometry() {
        var mesh = new GrassLighting();
        assertFalse(mesh.complete(0));
        assertTrue(mesh.record(BlockPos.ZERO, 0));
        assertFalse(mesh.record(BlockPos.ZERO, 12));
        assertFalse(mesh.complete(12));
        assertFalse(mesh.complete(20));
    }

    @Test
    public void updatesOnlyLightBytesAndRestoresEachHalfIndependently() {
        var mesh = new GrassLighting();
        var lower = new BlockPos(-11, 64, -4);
        assertTrue(mesh.record(lower, 0));
        assertTrue(mesh.record(lower.above(), 16));
        assertTrue(mesh.complete(32));
        for (int stride : new int[]{40, 60}) {
            var data = ByteBuffer.allocate(32 * stride).order(ByteOrder.nativeOrder());
            var expected = ByteBuffer.allocate(data.capacity()).order(ByteOrder.nativeOrder());
            for (int i = 0; i < 32; i++) expected.putInt(i * stride + 24, i < 16 ? 0xF00080 : 0xF00060);
            assertTrue(mesh.update(data, stride, 24, p -> p.equals(lower) ? 0xF00080 : 0xF00060));
            assertEquals(expected, data);
            assertFalse(mesh.update(data, stride, 24, p -> p.equals(lower) ? 0xF00080 : 0xF00060));
            assertTrue(mesh.update(data, stride, 24, p -> 0));
            assertEquals(ByteBuffer.allocate(data.capacity()), data);
        }
    }
}
