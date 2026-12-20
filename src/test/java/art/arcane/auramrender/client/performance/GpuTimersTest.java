package art.arcane.auramrender.client.performance;

import org.junit.Test;
import java.util.HashMap;
import java.util.Map;
import static art.arcane.auramrender.client.performance.FrameActivity.Lane.*;
import static org.junit.Assert.*;

public class GpuTimersTest implements GpuTimers.Clock {
    private int allocated, deleted;
    private final Map<Integer, Long> results = new HashMap<>();
    private final GpuTimers timers = new GpuTimers(this, 2);

    public int create() { return ++allocated; }
    private boolean busy;
    public boolean busy() { return busy; }
    public void begin(int id) { assertFalse(busy); busy = true; results.remove(id); }
    public void end() { assertTrue(busy); busy = false; }
    public boolean ready(int id) { return results.containsKey(id); }
    public long read(int id) { return results.get(id); }
    public void delete(int id) { deleted++; }

    @Test public void selectedBlissIsNotActiveOnTheVanillaPipeline() {
        assertFalse(FrameActivity.isBliss(false, "AuramBliss"));
        assertFalse(FrameActivity.isBliss(true, null));
        assertFalse(FrameActivity.isBliss(true, "OtherBliss"));
        assertTrue(FrameActivity.isBliss(true, "AuramBliss"));
        assertTrue(FrameActivity.isBliss(true, "aurambliss.ZIP"));
    }

    @Test public void onlyLabelsBlissOnTheMatchingExecutionPath() {
        assertEquals(FOG, identify("world0/composite3"));
        assertEquals(OTHER_QUAD, executed(false, false, FOG));
        assertEquals(OTHER_COMPUTE, executed(true, true, FOG));
        assertEquals(OTHER_QUAD, executed(true, false, identify("composite35")));
        assertEquals(LPV_DISPATCH, executed(true, true, identify("shadowcomp")));
        assertEquals(OUTPUT, executed(true, false, identify("final")));
    }

    @Test public void deliversOutOfOrderWithoutChangingPublishedFrames() {
        var first = new FrameWindow.Frame(1, 0, 0);
        var second = new FrameWindow.Frame(2, 100, 0);
        first.timed = second.timed = true;
        assertTrue(timers.begin(first, FOG));
        timers.end();
        assertTrue(timers.begin(second, LIGHT));
        timers.end();
        assertFalse(timers.begin(second, OUTPUT));
        var before = first.copy();
        results.put(2, 18L);
        timers.poll(200);
        assertEquals(18, second.copy().time(LIGHT));
        assertEquals(1, second.copy().dropped()[OUTPUT.ordinal()]);
        assertFalse(first.copy().valid(FOG));
        results.put(1, 8L);
        timers.poll(300);
        assertEquals(8, first.copy().time(FOG));
        assertFalse(before.valid(FOG));
        assertTrue(first.copy().valid(FOG));
        timers.clear(true);
        assertEquals(allocated, deleted);
    }

    @Test public void nestedScopesZeroRepeatedCallsTimeoutAndReset() {
        var timers = new GpuTimers(this, 3);
        var sample = new FrameWindow.Frame(1, 0, 0);
        sample.timed = true;
        assertTrue(timers.begin(sample, LOD_GPU));
        assertTrue(timers.begin(sample, OPAQUE_GPU));
        timers.end();
        timers.end();
        results.putAll(Map.of(1, 10L, 2, 20L, 3, 10L));
        timers.poll(100);
        assertEquals(40, sample.copy().time(LOD_GPU));
        assertEquals(20, sample.copy().time(OPAQUE_GPU));
        assertTrue(timers.begin(sample, OPAQUE_GPU));
        timers.end();
        assertTrue(timers.begin(sample, OTHER_COMPUTE));
        timers.end();
        results.putAll(Map.of(1, 0L, 2, -12L));
        timers.poll(150);
        assertEquals(3, allocated);
        assertFalse(sample.copy().valid(OPAQUE_GPU));
        assertEquals(1, sample.copy().zero()[OPAQUE_GPU.ordinal()]);
        assertEquals(1, sample.copy().invalid()[OTHER_COMPUTE.ordinal()]);
        assertTrue(timers.begin(sample, SKY));
        timers.end();
        timers.poll(3_000_000_000L);
        assertEquals(1, sample.copy().dropped()[SKY.ordinal()]);
        assertEquals(1, sample.copy().late()[SKY.ordinal()]);
        timers.clear(false);
        assertEquals(1, deleted);
        assertTrue(timers.begin(new FrameWindow.Frame(2, 100, 0), SKY));
        timers.clear(true);
        timers.end();
        assertEquals(2, deleted);
    }

    @Test public void leavesForeignTimerAloneAndDropsPartialParent() {
        var frame = new FrameWindow.Frame(1, 0, 0);
        frame.timed = true;
        busy = true;
        assertFalse(timers.begin(frame, SHADOW_GPU));
        assertTrue(busy);
        busy = false;
        assertTrue(timers.begin(frame, LOD_GPU));
        assertTrue(timers.begin(frame, OPAQUE_GPU));
        timers.end();
        timers.end();
        results.putAll(Map.of(1, 30L, 2, 42L));
        timers.poll(500);
        assertFalse(frame.copy().valid(LOD_GPU));
        assertTrue(frame.copy().valid(OPAQUE_GPU));
    }
}
