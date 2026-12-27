package art.arcane.auramrender.client.foliage;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;

import java.nio.ByteBuffer;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.function.LongConsumer;
import java.util.function.ToIntFunction;

public final class GrassLighting {
    private static final ThreadLocal<Long> LUCENT = new ThreadLocal<>();
    private static final Set<Long> PENDING = ConcurrentHashMap.newKeySet();
    private static final ConcurrentLinkedQueue<Long> QUEUE = new ConcurrentLinkedQueue<>();
    private final LongArrayList plants = new LongArrayList();
    private static final int VERTICES = 16;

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

    // Lucent calls both MC2 callbacks on its own thread. Only pass the key across.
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

    public boolean record(BlockPos pos, int precedingVertices) {
        if (precedingVertices != plants.size() * VERTICES) return false;
        plants.add(pos.asLong());
        return true;
    }

    public boolean complete(int vertices) {
        return !plants.isEmpty() && vertices == plants.size() * VERTICES;
    }

    public boolean update(ByteBuffer data, int stride, int offset, ToIntFunction<BlockPos> sample) {
        boolean changed = false;
        var pos = new BlockPos.MutableBlockPos();
        for (int i = 0; i < plants.size(); i++) {
            pos.set(plants.getLong(i));
            int light = sample.applyAsInt(pos);
            int start = i * VERTICES * stride + offset;
            if (data.getInt(start) != light) {
                for (int v = 0; v < VERTICES; v++) data.putInt(start + v * stride, light);
                changed = true;
            }
        }
        return changed;
    }
}
