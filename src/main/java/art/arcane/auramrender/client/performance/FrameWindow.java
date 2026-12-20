package art.arcane.auramrender.client.performance;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.List;

import static art.arcane.auramrender.client.performance.FrameActivity.Lane;
import static art.arcane.auramrender.client.performance.FrameActivity.Lane.*;

final class FrameWindow {
    static final long WINDOW = 5_000_000_000L;
    private static final int CAPACITY = 4096;
    private static final Lane[] LANES = Lane.values();
    private final ArrayDeque<Frame> history = new ArrayDeque<>();
    private long publishAt, truncatedUntil;
    private Snapshot published;

    record Present(String kind, long time, long source, long submitted, long renderStart) {}

    static final class Frame {
        final long id, start, cpuStart;
        private final long[] ns = new long[LANES.length];
        private final int[] calls = new int[LANES.length];
        private final int[] pending = new int[LANES.length];
        private final int[] invalid = new int[LANES.length];
        private final int[] dropped = new int[LANES.length];
        private final int[] late = new int[LANES.length];
        private final int[] zero = new int[LANES.length];
        long uploadBytes;
        int uploads, indirectDraws;
        int resident = -1, targets = -1, renderWidth, renderHeight;
        private Sample published;
        boolean moving, turning, wet;
        int real, generated, repeated;
        long flowStart;
        List<Present> events = List.of();
        int cap;
        boolean timed;
        private int waitDepth;
        private long waitFrom;

        Frame(long id, long start, long cpuStart) {
            this.id = id;
            this.start = start;
            this.cpuStart = cpuStart;
        }

        void beginWait(long now) {
            if (waitDepth++ == 0) waitFrom = now;
        }

        void endWait(long now) {
            if (waitDepth > 0 && --waitDepth == 0) add(WAIT, now - waitFrom);
        }

        boolean hasFlow() { return calls[FLOW.ordinal()] != 0; }

        void add(Lane lane, long nanos) {
            add(lane, nanos, 1);
        }

        void add(Lane lane, long nanos, int count) {
            calls[lane.ordinal()] += count;
            ns[lane.ordinal()] += nanos;
        }

        void request(Lane lane) {
            calls[lane.ordinal()]++;
            pending[lane.ordinal()]++;
        }

        void resolve(Lane lane, long nanos) {
            published = null;
            int index = lane.ordinal();
            pending[index]--;
            if (nanos == 0) zero[index]++;
            else if (nanos < 0 || nanos > 2_000_000_000L) invalid[index]++;
            else ns[index] += nanos;
        }

        void drop(Lane lane, boolean expired) {
            published = null;
            pending[lane.ordinal()]--;
            dropped[lane.ordinal()]++;
            if (expired) late[lane.ordinal()]++;
        }

        void close(long end, long cpuEnd) {
            add(FRAME, end - start);
            add(WORK, Math.max(0, end - start - ns[WAIT.ordinal()]));
            if (cpuStart >= 0 && cpuEnd >= cpuStart) add(CPU, cpuEnd - cpuStart);
        }

        Sample copy() {
            if (published == null) published = new Sample(id, start, ns.clone(), calls.clone(), pending.clone(), invalid.clone(),
                    dropped.clone(), late.clone(), zero.clone(), timed, uploads, uploadBytes, indirectDraws,
                    resident, targets, renderWidth, renderHeight,
                    real, generated, repeated, flowStart, events, cap, moving, turning, wet);
            return published;
        }
    }

    record Sample(long id, long start, long[] ns, int[] calls, int[] pending, int[] invalid,
                  int[] dropped, int[] late, int[] zero, boolean timed, int uploads, long uploadBytes, int indirectDraws,
                  int resident, int targets, int renderWidth, int renderHeight,
                  int real, int generated, int repeated, long flowStart, List<Present> events,
                  int cap, boolean moving, boolean turning, boolean wet) {
        long time(Lane lane) { return ns[lane.ordinal()]; }
        boolean rendered() { return calls[WORLD.ordinal()] > 0 && calls[GAME.ordinal()] > 0; }
        boolean valid(Lane lane) {
            int index = lane.ordinal();
            return (!lane.gpu || timed) && pending[index] == 0 && invalid[index] == 0 && dropped[index] == 0 && zero[index] == 0
                    && (calls[index] > 0 || lane.always());
        }
    }

    record Stats(double mean, long p95, int valid, int calls, int pending, int invalid, int dropped, int late, int zero) {}

    record Snapshot(List<Sample> timeline, Stats[] stats, int renders, int real, int generated, int repeated,
                    long duration, int worst, boolean truncated) {
        Stats get(Lane lane) { return stats[lane.ordinal()]; }
        double rate(int count) { return count * 1e9 / duration; }
    }

    void reset() {
        history.clear();
        published = null;
        publishAt = truncatedUntil = 0;
    }

    Snapshot snapshot() { return published; }

    void complete(Frame frame, long now, long cpuEnd) {
        frame.close(now, cpuEnd);
        while (!history.isEmpty() && history.getFirst().start < now - WINDOW) history.removeFirst();
        if (history.size() == CAPACITY) truncatedUntil = history.removeFirst().start + WINDOW;
        history.addLast(frame);
        if (published != null && now < publishAt) return;
        publishAt = now + 500_000_000L;
        var samples = history.stream().map(Frame::copy).toList();
        int renders = 0, worst = -1, real = 0, generated = 0, repeated = 0;
        for (int index = 0; index < samples.size(); index++) {
            Sample sample = samples.get(index);
            real += sample.real;
            generated += sample.generated;
            repeated += sample.repeated;
            if (!sample.rendered()) continue;
            renders++;
            if (worst < 0 || sample.time(WORK) > samples.get(worst).time(WORK)) worst = index;
        }
        Stats[] stats = new Stats[LANES.length];
        long[] values = new long[renders];
        for (Lane lane : LANES) {
            int count = 0, calls = 0, pending = 0, invalid = 0, dropped = 0, late = 0, zero = 0;
            long sum = 0;
            int index = lane.ordinal();
            for (Sample sample : samples) {
                if (!sample.rendered()) continue;
                calls += sample.calls[index];
                pending += sample.pending[index];
                invalid += sample.invalid[index];
                dropped += sample.dropped[index];
                late += sample.late[index];
                zero += sample.zero[index];
                if (!sample.valid(lane)) continue;
                values[count++] = sample.time(lane);
                sum += sample.time(lane);
            }
            Arrays.sort(values, 0, count);
            stats[index] = new Stats(count == 0 ? 0 : (double) sum / count,
                    count == 0 ? 0 : values[count - 1 - count / 20], count, calls, pending, invalid, dropped, late, zero);
        }
        published = new Snapshot(samples, stats, renders, real, generated, repeated,
                now - samples.get(0).start, worst, now < truncatedUntil);
    }
}
