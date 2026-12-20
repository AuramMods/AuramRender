package art.arcane.auramrender.client.performance;

import org.junit.Test;
import static art.arcane.auramrender.client.performance.FrameActivity.Lane.*;
import static org.junit.Assert.*;

public class FrameWindowTest {
    private final FrameWindow window = new FrameWindow();
    private static final long MS = 1_000_000L;

    @Test public void subtractsOnlyWaitAndKeepsIndependentWorstFrame() {
        var first = new FrameWindow.Frame(1, 0, 0);
        first.add(GAME, 7 * MS);
        first.add(WORLD, 6 * MS);
        first.add(TICK, 10 * MS);
        first.add(TICK, 11 * MS);
        first.add(LIMIT, 65 * MS);
        first.beginWait(20 * MS);
        first.beginWait(30 * MS);
        first.endWait(45 * MS);
        first.endWait(70 * MS);
        first.beginWait(75 * MS);
        first.endWait(85 * MS);
        first.add(SWAP, 4 * MS);
        first.generated = 3;
        window.complete(first, 100 * MS, 30 * MS);
        var next = new FrameWindow.Frame(2, 100 * MS, -1);
        next.add(GAME, 200 * MS);
        next.add(WORLD, 190 * MS);
        next.repeated = 2;
        window.complete(next, 600 * MS, -1);
        var view = window.snapshot();
        assertEquals(270 * MS, view.get(WORK).mean(), 0);
        assertEquals(300 * MS, view.get(FRAME).mean(), 0);
        assertEquals(2 / 0.6, view.rate(view.renders()), 0.0001);
        assertEquals(5, view.rate(view.generated()), 0);
        assertEquals(2, view.repeated());
        assertEquals(1, view.get(CPU).valid());
        assertEquals(2, view.get(TICK).calls());
        assertEquals(10.5 * MS, view.get(TICK).mean(), 0);
        assertEquals(0, view.timeline().get(view.worst()).time(TICK));
        assertEquals(40 * MS, view.timeline().get(0).time(WORK));
    }

    @Test public void nearestRankStablePublicationExpiryAndReset() {
        for (int index = 0; index < 21; index++) {
            var sample = new FrameWindow.Frame(index, index * 25 * MS, -1);
            sample.add(GAME, index * MS);
            if (index > 0) sample.add(WORLD, index * MS);
            window.complete(sample, (index + 1) * 25 * MS, -1);
            if (index < 20) assertEquals(0, window.snapshot().renders());
        }
        assertEquals(19 * MS, window.snapshot().get(GAME).p95());
        assertEquals(20, window.snapshot().renders());
        assertEquals(20 / .525, window.snapshot().rate(20), 0.0001);
        window.complete(new FrameWindow.Frame(21, 525 * MS, -1), 5525 * MS, -1);
        assertEquals(0, window.snapshot().renders());
        window.reset();
        assertNull(window.snapshot());
    }
}
