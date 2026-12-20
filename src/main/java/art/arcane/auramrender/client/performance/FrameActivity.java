package art.arcane.auramrender.client.performance;

import art.arcane.auram.weather.client.WeatherClient;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import java.lang.management.ManagementFactory;
import java.lang.management.ThreadMXBean;
import art.arcane.auramrender.client.performance.FrameWindow.Frame;
import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;
import static org.lwjgl.opengl.GL33C.*;

/** All capture and GL operations run on the client render thread. */
public final class FrameActivity {
    public enum Lane {
        FRAME("Loop cadence", 0xfff7f8ff), WORK("Wall less cap wait", 0xff80efd1),
        CPU("Render thread CPU", 0xffffdb89), GAME("Game renderer", 0xff9ed7b5),
        WAIT("Cap wait", 0xffc2a9a1), FLIP("Flip + events", 0xff96bad7),
        SWAP("Swap buffers", 0xff96bad7), FLOW("Flow handoff", 0xff96bad7),
        ASYNC_SWAP("Presenter swap", 0xff9cbaff), REST("Presenter park", 0xff9cbaff),
        ACQUIRE("Flow acquire", 0xff96bad7),
        SUBMIT("Flow submit", 0xff96bad7), QUEUE("Replay queue", 0xff96bad7),
        BLIT("Blit to screen", 0xff96bad7), FLOOD("Flood fill · host", 0xffffb957),
        VAPOR("Vapor · host", 0xff8edef2), WEATHER("Weather · host", 0xff629bff),
        PARTICLES("Particles · host", 0xffe9a1df), LIGHT("Lighting · GPU", 0xffffdf83),
        FOG("Fog + vapor · GPU", 0xffa5c8fa), RAIN("Rain + post · GPU", 0xff77dca8),
        FLOOD_GPU("Flood fill · GPU", 0xffeda566),
        WORLD("World render · host", 0xff9ed7b5), TICK("Client tick · host", 0xffe6d69c),
        SHADOW("Shadows · host", 0xffbea5f7), TERRAIN("Near terrain · host", 0xffa8c47d),
        UPLOAD("Chunk upload · host", 0xffe29390), LOD("Voxy pipeline", 0xff63c4ac),
        ATLAS("Texture tick · host", 0xffdfbc93), PRESENT("Swap + events · host", 0xff96bad7),
        LIMIT("FPS limiter · host", 0xffc2a9a1);
        final String label;
        final int color;
        Lane(String label, int color) {
            this.label = label;
            this.color = color;
        }
        boolean always() { return this == TICK || this == LIMIT || this == WAIT; }
    }
    static final FrameWindow window = new FrameWindow();
    private static final ThreadMXBean cpu = ManagementFactory.getThreadMXBean();
    private static long nextId;
    private static Thread renderThread;
    private static int width, height;
    private static boolean paused, bliss;
    private static volatile Presentations presentations;
    private static final class Presentations {
        private int real, generated, repeated;
        private final long since = System.nanoTime();
        private final long[] nanos = new long[Lane.values().length];
        private final int[] counts = new int[nanos.length];
        synchronized void background(Lane lane, long start, long end) {
            if (start < since) return;
            nanos[lane.ordinal()] += end - start;
            counts[lane.ordinal()]++;
        }
        synchronized void record(String kind) {
            switch (kind) {
                case "REAL" -> real++;
                case "GENERATED" -> generated++;
                case "REPEAT" -> repeated++;
            }
        }
        synchronized void drain(Frame target) {
            target.real = real;
            target.generated = generated;
            target.repeated = repeated;
            real = generated = repeated = 0;
            for (Lane lane : BACKGROUND) {
                int index = lane.ordinal();
                if (counts[index] > 0) target.add(lane, nanos[index], counts[index]);
                nanos[index] = counts[index] = 0;
            }
        }
    }
    private static final Lane[] BACKGROUND = {Lane.ASYNC_SWAP, Lane.REST};
    public static long backgroundStart() { return presentations == null ? 0 : System.nanoTime(); }
    public static void backgroundEnd(Lane lane, long start) {
        var current = presentations;
        if (start != 0 && current != null) current.background(lane, start, System.nanoTime());
    }
    public static void swapEnd(long start) {
        if (Thread.currentThread() == renderThread) finish(Lane.SWAP, start);
        else backgroundEnd(Lane.ASYNC_SWAP, start);
    }
    public static void presented(Object kind) {
        var current = presentations;
        if (current != null && kind instanceof Enum<?> value) current.record(value.name());
    }
    private static long cpuTime() {
        return cpu.isCurrentThreadCpuTimeSupported() ? cpu.getCurrentThreadCpuTime() : -1;
    }
    private record Query(int id, Frame frame, Lane lane) {}
    private static final ArrayDeque<Query> pending = new ArrayDeque<>();
    private static final ArrayDeque<Integer> idle = new ArrayDeque<>();
    private static final Map<Integer, Lane> programs = new HashMap<>();
    private static Query activeQuery;
    private static Frame frame;
    private static boolean enabled;
    private static Object world;
    private static double x, y, z;
    private static float yaw, pitch;

    private FrameActivity() {}
    public static boolean enabled() { return enabled; }
    public static void toggle() {
        enabled = !enabled;
        clear();
    }
    public static void clear() {
        frame = null;
        presentations = null;
        window.reset();
        while (!pending.isEmpty()) glDeleteQueries(pending.remove().id);
        while (!idle.isEmpty()) glDeleteQueries(idle.remove());
        world = null;
    }
    public static void frameStart() {
        if (!enabled) return;
        var mc = Minecraft.getInstance();
        int newWidth = mc.getWindow().getWidth(), newHeight = mc.getWindow().getHeight();
        boolean newBliss = art.arcane.auram.weather.client.WeatherTexture.isAuramBliss();
        if (mc.level != world || mc.isPaused() != paused || width != newWidth || height != newHeight || bliss != newBliss) clear();
        width = newWidth;
        height = newHeight;
        paused = mc.isPaused();
        bliss = newBliss;
        world = mc.level;
        if (world == null || mc.player == null || paused) {
            if (frame != null) clear();
            return;
        }
        renderThread = Thread.currentThread();
        long now = System.nanoTime();
        long threadTime = cpuTime();
        collect();
        var camera = mc.gameRenderer.getMainCamera();
        var pos = camera.getPosition();
        if (frame != null) {
            frame.moving = pos.distanceToSqr(x, y, z) > 0.00001;
            frame.turning = Math.abs(Mth.wrapDegrees(camera.getYRot() - yaw)) + Math.abs(camera.getXRot() - pitch) > 0.1;
            frame.wet = WeatherClient.shaderPrecipitation(pos.x, pos.z) > 0.05;
            presentations.drain(frame);
            window.complete(frame, now, threadTime);
        } else {
            presentations = new Presentations();
        }
        x = pos.x; y = pos.y; z = pos.z;
        yaw = camera.getYRot(); pitch = camera.getXRot();
        frame = new Frame(++nextId, now, threadTime);
    }
    public static long start() { return frame == null || Thread.currentThread() != renderThread ? 0 : System.nanoTime(); }
    public static void cap(int limit) { if (frame != null) frame.cap = limit; }
    public static void vanillaSwap(long start) {
        if (frame != null && !frame.hasFlow()) finish(Lane.SWAP, start);
    }
    public static void finish(Lane lane, long start) {
        if (start == 0 || frame == null || start < frame.start) return;
        frame.add(lane, System.nanoTime() - start);
    }
    public static void beginWait() { if (frame != null) frame.beginWait(System.nanoTime()); }
    public static void endWait() { if (frame != null) frame.endWait(System.nanoTime()); }
    public static void program(int id, String name) {
        String pass = name.substring(name.lastIndexOf('/') + 1);
        Lane lane = switch (pass) {
            case "composite1", "composite2" -> Lane.LIGHT;
            case "composite", "composite3" -> Lane.FOG;
            case "composite12" -> Lane.RAIN;
            case "shadowcomp" -> Lane.FLOOD_GPU;
            default -> null;
        };
        programs.remove(id);
        if (lane != null) programs.put(id, lane);
    }

    public static void forget(int id) { programs.remove(id); }
    public static boolean beginProgram() {
        return beginGpu(currentLane());
    }
    public static Lane currentLane() {
        if (frame == null || !art.arcane.auram.weather.client.WeatherTexture.isAuramBliss()) return null;
        return programs.get(glGetInteger(GL_CURRENT_PROGRAM));
    }
    public static boolean beginGpu(Lane lane) {
        if (lane == null || frame == null || Thread.currentThread() != renderThread) return false;
        frame.request(lane);
        if (activeQuery != null || pending.size() >= 96 || glGetQueryi(GL_TIME_ELAPSED, GL_CURRENT_QUERY) != 0) {
            frame.resolve(lane, -1);
            return false;
        }
        int id = idle.isEmpty() ? glGenQueries() : idle.remove();
        glBeginQuery(GL_TIME_ELAPSED, id);
        activeQuery = new Query(id, frame, lane);
        return true;
    }
    public static void endGpu(boolean started) {
        if (!started) return;
        glEndQuery(GL_TIME_ELAPSED);
        pending.add(activeQuery);
        activeQuery = null;
    }
    private static void collect() {
        while (!pending.isEmpty()) {
            var q = pending.peek();
            if (glGetQueryObjecti(q.id, GL_QUERY_RESULT_AVAILABLE) == 0) break;
            q.frame.resolve(q.lane, glGetQueryObjectui64(q.id, GL_QUERY_RESULT));
            idle.add(pending.remove().id);
        }
    }
}
