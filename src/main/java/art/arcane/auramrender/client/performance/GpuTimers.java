package art.arcane.auramrender.client.performance;

import java.util.ArrayDeque;
import static art.arcane.auramrender.client.performance.FrameActivity.Lane;
import static art.arcane.auramrender.client.performance.FrameWindow.Frame;

final class GpuTimers {
    interface Clock {
        int create();
        boolean busy();
        void begin(int id);
        void end();
        boolean ready(int id);
        long read(int id);
        void delete(int id);
    }

    private static final long TIMEOUT = 2_000_000_000L;
    private final int capacity;
    private final Clock clock;
    private final ArrayDeque<Segment> free = new ArrayDeque<>();
    private final ArrayDeque<Segment> pending = new ArrayDeque<>();
    private Scope current;
    private Segment active;
    private int allocated;

    private static final class Scope {
        final Frame frame;
        final Lane lane;
        final Scope parent;
        int outstanding;
        long nanos;
        boolean dropped, invalid, late;

        Scope(Frame frame, Lane lane, Scope parent) {
            this.frame = frame;
            this.lane = lane;
            this.parent = parent;
        }

        void resolve(long elapsed, boolean lost) {
            dropped |= lost;
            invalid |= elapsed < 0 || elapsed > TIMEOUT;
            nanos += elapsed;
            if (--outstanding != 0) return;
            if (dropped) frame.drop(lane, late);
            else frame.resolve(lane, invalid ? -1 : nanos);
        }
    }

    private static final class Segment {
        final int id;
        Scope owner;
        Segment(int id) { this.id = id; }

        void deliver(long value, boolean expired) {
            for (Scope scope = owner; scope != null; scope = scope.parent) {
                scope.late |= expired;
                scope.resolve(value, expired);
            }
            owner = null;
        }
    }

    GpuTimers(Clock clock, int capacity) {
        this.clock = clock;
        this.capacity = capacity;
    }

    boolean begin(Frame frame, Lane lane) {
        frame.request(lane);
        if ((free.isEmpty() && allocated == capacity) || (active == null && clock.busy())) {
            frame.drop(lane, false);
            return false;
        }
        pause();
        current = new Scope(frame, lane, current);
        if (!resume()) {
            current = current.parent;
            frame.drop(lane, false);
            return false;
        }
        return true;
    }

    private boolean resume() {
        active = free.poll();
        if (active == null) {
            int id = allocated == capacity ? 0 : clock.create();
            if (id == 0) {
                for (Scope scope = current; scope != null; scope = scope.parent) scope.dropped = true;
                return false;
            }
            active = new Segment(id);
            allocated++;
        }
        active.owner = current;
        for (Scope scope = current; scope != null; scope = scope.parent) scope.outstanding++;
        clock.begin(active.id);
        return true;
    }

    private void pause() {
        if (active == null) return;
        clock.end();
        pending.add(active);
        active = null;
    }

    void end() {
        if (current == null) return;
        pause();
        current = current.parent;
        if (current != null) resume();
    }

    void poll(long now) {
        if (current != null) {
            for (Scope scope = current; scope != null; scope = scope.parent) scope.dropped = true;
            pause();
            current = null;
        }
        for (int left = pending.size(); left > 0; left--) {
            Segment segment = pending.remove();
            if (now - segment.owner.frame.start > TIMEOUT) {
                segment.deliver(0, true);
                clock.delete(segment.id);
                allocated--;
            } else if (clock.ready(segment.id)) {
                segment.deliver(clock.read(segment.id), false);
                free.add(segment);
            } else pending.add(segment);
        }
    }

    void clear(boolean sameContext) {
        if (sameContext) {
            pause();
            free.forEach(segment -> clock.delete(segment.id));
            pending.forEach(segment -> clock.delete(segment.id));
        }
        current = null;
        active = null;
        free.clear();
        pending.clear();
        allocated = 0;
    }
}
