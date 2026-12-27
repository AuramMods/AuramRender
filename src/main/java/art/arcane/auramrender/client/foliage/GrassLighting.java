package art.arcane.auramrender.client.foliage;

import it.unimi.dsi.fastutil.ints.IntArrayList;
import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;

import java.nio.ByteBuffer;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.Executor;
import java.util.function.LongConsumer;
import java.util.function.ToIntBiFunction;

public final class GrassLighting {
    private static final ThreadLocal<Long> LUCENT = new ThreadLocal<>();
    private static final Set<Long> PENDING = ConcurrentHashMap.newKeySet();
    private static final ConcurrentLinkedQueue<Long> QUEUE = new ConcurrentLinkedQueue<>();
    private final LongArrayList samples = new LongArrayList();
    private final LongArrayList plants = new LongArrayList();
    private final IntArrayList ends = new IntArrayList();
    private int vertices;

    public interface Writer {
        void auram$track(GrassLighting lighting);
        GrassLighting auram$tracked();
    }

    public static void enqueueLucent(Executor client, long key, Runnable update) {
        client.execute(() -> fromLucent(key, update));
    }

    public static void fromLucent(long key, Runnable update) {
        Long previous = LUCENT.get();
        LUCENT.set(key);
        try {
            update.run();
        } finally {
            if (previous == null) LUCENT.remove();
            else LUCENT.set(previous);
        }
    }

    // The callbacks may run on the light worker or the client thread. Only queue the key.
    public static boolean defer(int x, int y, int z) {
        Long key = LUCENT.get();
        if (key == null || key != SectionPos.asLong(x, y, z)) return false;
        if (PENDING.add(key)) QUEUE.add(key);
        return true;
    }

    public static void clear() {
        QUEUE.clear();
        PENDING.clear();
    }

    // FIFO prevents a moving source from continually jumping ahead of the previous light's removal.
    public static void drain(LongConsumer refresh) {
        long start = System.nanoTime();
        for (int i = 0; i < 32; i++) {
            Long key = QUEUE.poll();
            if (key == null) break;
            if (PENDING.remove(key)) refresh.accept(key);
            if (System.nanoTime() - start >= 1_000_000L) break;
        }
    }

    // Each flat, unculled quad provides one light sample for four vertices.
    // Collapse consecutive quads sharing both the plant and its sample location.
    public void recordQuad(BlockPos plant, BlockPos sample) {
        long key = plant.asLong();
        long lightPos = sample.asLong();
        vertices += 4;
        int last = plants.size() - 1;
        if (last >= 0 && plants.getLong(last) == key && samples.getLong(last) == lightPos) {
            ends.set(last, vertices);
        } else {
            plants.add(key);
            samples.add(lightPos);
            ends.add(vertices);
        }
    }

    public boolean complete(int count) {
        return vertices != 0 && count == vertices;
    }

    public boolean update(ByteBuffer data, int stride, int offset, ToIntBiFunction<BlockPos, BlockPos> sample) {
        boolean changed = false;
        var plant = new BlockPos.MutableBlockPos();
        var pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < plants.size(); i++) {
            plant.set(plants.getLong(i));
            pos.set(samples.getLong(i));
            int light = sample.applyAsInt(plant, pos);
            int first = i == 0 ? 0 : ends.getInt(i - 1);
            int start = first * stride + offset;
            if (data.getInt(start) != light) {
                for (int v = first; v < ends.getInt(i); v++) data.putInt(offset + v * stride, light);
                changed = true;
            }
        }
        return changed;
    }
}
