package art.arcane.auramrender.client.performance;

public final class GpuUsageWindow {
    private static final long SECOND = 1_000_000_000L;
    private final long[] times = new long[1024];
    private final double[] values = new double[times.length];
    private int first, size;
    private double sum, displayed;
    private long publishedAt;
    private Object world, lastProfile;

    public void begin(Object level, Object profile) {
        if (level == world) return;
        world = level;
        lastProfile = profile;
        first = size = 0;
        sum = displayed = 0;
    }

    public void record(Object profile, double percent, long now) {
        if (world == null || profile == lastProfile) return;
        lastProfile = profile;
        if (!Double.isFinite(percent) || percent <= 0) return;
        expire(now);
        if (size == times.length) removeFirst();
        int index = (first + size++) % times.length;
        times[index] = now;
        values[index] = Math.min(100, percent);
        sum += values[index];
    }

    public double display(double original, long now) {
        if (world == null) return original;
        expire(now);
        if (size == 0) return 0;
        if (displayed == 0 || now - publishedAt >= SECOND / 4) {
            displayed = sum / size;
            publishedAt = now;
        }
        return displayed;
    }

    private void expire(long now) {
        while (size > 0 && now - times[first] >= SECOND) removeFirst();
        if (size == 0) sum = displayed = 0;
    }

    private void removeFirst() {
        sum -= values[first];
        first = (first + 1) % times.length;
        size--;
    }
}
