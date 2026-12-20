package art.arcane.auramrender.client.performance;

import org.junit.Test;
import static org.junit.Assert.*;

public class GpuUsageWindowTest {
    private static final long MS = 1_000_000L;
    private final GpuUsageWindow usage = new GpuUsageWindow();

    @Test public void smoothsOnlyDistinctCompletedQueriesAndExpiresByTime() {
        var profile = new Object();
        usage.begin(this, null);
        usage.record(profile, 20, 0);
        assertEquals(20, usage.display(90, 0), 0);
        usage.record(profile, 20, 100 * MS);
        usage.record(new Object(), 90, 200 * MS);
        assertEquals(20, usage.display(90, 200 * MS), 0);
        assertEquals(55, usage.display(0, 250 * MS), 0);
        assertEquals(90, usage.display(0, 1000 * MS), 0);
        assertEquals(0, usage.display(90, 1200 * MS), 0);
    }

    @Test public void ignoresStaleAndInvalidReadingsOnReopenAndWorldChange() {
        var prior = new Object();
        usage.begin(this, prior);
        usage.record(prior, 98, 0);
        usage.record(new Object(), Double.NaN, 1);
        usage.record(new Object(), 0, 2);
        assertEquals(0, usage.display(90, 3), 0);
        usage.record(new Object(), 150, 4);
        usage.record(new Object(), 40, 5);
        assertEquals(70, usage.display(0, 6), 0);
        usage.begin(null, prior);
        assertEquals(17, usage.display(17, 7), 0);
        usage.begin(this, prior);
        usage.record(prior, 98, 8);
        assertEquals(0, usage.display(0, 9), 0);
        usage.record(new Object(), 21, 10);
        usage.begin(new Object(), prior);
        assertEquals(0, usage.display(0, 11), 0);
    }

    @Test public void debugAndDetailedTimersNeverOwnTheSameRender() {
        int debug = 0;
        for (int id = 1; id <= 60; id++) {
            var frame = new FrameWindow.Frame(id, 0, 0);
            frame.timed = true;
            boolean reserved = frame.reserveDebugTimer();
            if (reserved) debug++;
            assertEquals(!reserved, frame.timed);
            assertTrue(new FrameWindow.Frame(id, 0, 0).reserveDebugTimer());
        }
        assertEquals(20, debug);
    }
}
