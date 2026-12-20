package art.arcane.auramrender.client.performance;

import org.junit.Test;
import com.google.gson.JsonParser;
import java.io.StringWriter;
import java.util.List;
import java.util.Map;
import static art.arcane.auramrender.client.performance.FrameActivity.Lane.*;
import static org.junit.Assert.*;

public class FrameWindowTest {
    private final FrameWindow window = new FrameWindow();
    private static final long MS = 1_000_000L;

    @Test public void selectionPinsOneGenerationAndSkipsNonRenderingLoops() throws Exception {
        var first = new FrameWindow.Frame(42, 500 * MS, -1);
        first.add(GAME, 30 * MS);
        first.add(WORLD, 25 * MS);
        first.garbageCollection(1, 2);
        first.timed = true;
        first.request(FOG);
        first.flowStart = 501 * MS;
        window.complete(first, 600 * MS, -1);
        window.complete(new FrameWindow.Frame(43, 600 * MS, -1), 610 * MS, -1);
        var last = new FrameWindow.Frame(44, 610 * MS, -1);
        last.add(GAME, 200 * MS);
        last.add(WORLD, 100 * MS);
        last.garbageCollection(-1, -1);
        last.add(SKY, 0);
        last.generated = 1;
        last.events = List.of(new FrameWindow.Present("GENERATED", 620 * MS, 8, 605 * MS, first.flowStart));
        window.complete(last, 1200 * MS, -1);
        window.toggleFreeze();
        var held = window.snapshot();
        assertEquals(2, held.renders());
        assertEquals(1, held.get(GC).valid());
        assertEquals(2 * MS, held.get(GC).p95());
        assertEquals(-1, window.selected());
        window.selectWorst();
        assertEquals(2, window.selected());
        window.step(-1);
        assertEquals(0, window.selected());
        first.resolve(FOG, 50);
        window.complete(new FrameWindow.Frame(45, 1200 * MS, -1), 2000 * MS, -1);
        assertSame(held, window.snapshot());
        var out = new StringWriter();
        FrameExport.write(out, held, window.selected(), new FrameExport.Context("OpenGL", 1600, 900, true, "elapsed", Map.of()));
        var data = JsonParser.parseString(out.toString()).getAsJsonObject();
        assertEquals(42, data.get("selectedId").getAsLong());
        assertEquals(44, data.get("worstId").getAsLong());
        assertEquals(2 / .7, data.get("fps").getAsDouble(), 1e-8);
        var frames = data.getAsJsonArray("frames");
        var lanes = frames.get(0).getAsJsonObject().getAsJsonObject("lanes");
        assertFalse(lanes.getAsJsonObject("FOG").has("ns"));
        assertFalse(lanes.getAsJsonObject("FOG").has("percent"));
        assertEquals(30, lanes.getAsJsonObject("GAME").get("percent").getAsDouble(), 0);
        var game = data.getAsJsonObject("lanes").getAsJsonObject("GAME");
        assertEquals((30 + 20000.0 / 590) / 2, game.get("meanPercent").getAsDouble(), 1e-8);
        assertEquals(20000.0 / 590, game.get("p95Percent").getAsDouble(), 1e-8);
        assertEquals(115 * MS, game.get("meanNs").getAsDouble(), 0);
        assertEquals("pending", lanes.getAsJsonObject("FOG").get("status").getAsString());
        assertEquals("unavailable", lanes.getAsJsonObject("CPU").get("status").getAsString());
        assertFalse(lanes.has("OTHER_QUAD"));
        var end = frames.get(2).getAsJsonObject();
        assertEquals(110 * MS, end.get("offsetNs").getAsLong());
        assertEquals("counted", end.getAsJsonObject("lanes").getAsJsonObject("SKY").get("status").getAsString());
        assertEquals(42, end.getAsJsonArray("presents").get(0).getAsJsonObject().get("sourceId").getAsLong());
        window.step(1);
        assertEquals(2, window.selected());
        window.toggleFreeze();
        assertEquals(50, window.snapshot().get(FOG).p95());
        window.selectWorst();
        window.reset();
        window.step(1);
        assertEquals(-1, window.selected());
        assertFalse(window.frozen());
        assertNull(window.snapshot());
    }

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
        assertEquals(70, view.get(WORK).meanPercent(), 0);
        assertEquals(30, view.get(WAIT).meanPercent(), 0);
        assertEquals(23.5, view.get(GAME).meanPercent(), 0);
        assertEquals(10.5, view.get(TICK).meanPercent(), 0);
        assertEquals(21, view.get(TICK).p95Percent(), 0);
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

    @Test public void percentilesRankSharesNotDurationsAndExcludeUntimedDraws() {
        var first = new FrameWindow.Frame(1, 0, 0);
        first.add(GAME, 90 * MS);
        first.add(WORLD, 85 * MS);
        first.timed = true;
        first.request(FOG);
        window.complete(first, 100 * MS, 0);
        assertEquals(0, window.snapshot().get(FOG).valid());
        first.resolve(FOG, 20 * MS);
        var next = new FrameWindow.Frame(2, 100 * MS, 0);
        next.add(GAME, 100 * MS);
        next.add(WORLD, 95 * MS);
        next.add(FOG, 0);
        window.complete(next, 600 * MS, 0);
        var view = window.snapshot();
        assertEquals(100 * MS, view.get(GAME).p95());
        assertEquals(90, view.get(GAME).p95Percent(), 0);
        assertEquals(55, view.get(GAME).meanPercent(), 0);
        assertEquals(2, view.get(FOG).calls());
        assertEquals(1, view.get(FOG).valid());
        assertEquals(20, view.get(FOG).meanPercent(), 0);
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

    @Test public void boundsHighRateHistoryAndSeparatesMissingFromInactive() {
        for (int index = 0; index <= 4100; index++) {
            var sample = new FrameWindow.Frame(index, index * 100_000L, 0);
            sample.add(GAME, 70);
            sample.add(WORLD, 50);
            if (index == 4100) sample.add(FOG, 0);
            window.complete(sample, index == 4100 ? 600 * MS : (index + 1) * 100_000L, 20);
        }
        var snapshot = window.snapshot();
        assertTrue(snapshot.truncated());
        assertEquals(4096, snapshot.renders());
        assertEquals(5, snapshot.timeline().get(0).id());
        assertEquals(0, snapshot.get(FOG).valid());
        assertEquals(1, snapshot.get(FOG).calls());
        assertEquals(0, snapshot.get(OTHER_QUAD).calls());
    }
}
