package art.arcane.auramrender.client.performance;

import art.arcane.auram.weather.client.WeatherClient;
import net.irisshaders.iris.Iris;
import net.irisshaders.iris.api.v0.IrisApi;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import java.lang.management.ManagementFactory;
import java.lang.management.GarbageCollectorMXBean;
import java.lang.management.ThreadMXBean;
import art.arcane.auramrender.client.performance.FrameWindow.Frame;
import org.lwjgl.opengl.GL;
import org.lwjgl.glfw.GLFW;
import java.util.HashMap;
import java.util.ArrayList;
import java.util.List;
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
        PARTICLES("Particles · host", 0xffe9a1df),
        WORLD("World render · host", 0xff9ed7b5), TICK("Client tick · host", 0xffe6d69c),
        GC("GC · process ~", 0xffffdb89), FOLIAGE("Nearest foliage", 0xffa8c47d),
        WIND("LightDust wind", 0xff8edef2), HORIZON("Living Horizon", 0xff9ed7b5),
        SHADOW("Shadows · host", 0xffbea5f7), TERRAIN("Near terrain · host", 0xffa8c47d),
        UPLOAD("Chunk upload · host", 0xffe29390), LOD("Voxy pipeline", 0xff63c4ac),
        ATLAS("Texture tick · host", 0xffdfbc93), PRESENT("Swap + events · host", 0xff96bad7),
        LIMIT("FPS limiter · host", 0xffc2a9a1),
        PRE_PIPELINE("Before pipeline", 0xff63c4ac), PIPELINE("Run pipeline", 0xff63c4ac),
        POST_PIPELINE("After pipeline", 0xff63c4ac), STREAM("Upload stream tick", 0xff63c4ac),
        BAKERY("Model bakery tick", 0xff63c4ac), PRIMARY("Visibility + update", 0xff63c4ac),
        DEPTH("Depth / stencil", 0xff63c4ac), HIZ("Hi-Z mip chain", 0xff63c4ac),
        CAPTURE("LOD view capture", 0xff63c4ac), UPDATE("Direct LOD update", 0xff63c4ac),
        TRAVERSE("Traversal", 0xff63c4ac), BUILD("Build draw lists", 0xff63c4ac),
        COVERAGE("Near coverage", 0xff63c4ac), COMMIT("Upload commit", 0xff63c4ac),
        OPAQUE("Opaque pass", 0xff63c4ac), TEMPORAL("Temporal pass", 0xff63c4ac),
        TRANSLUCENT("Translucent pass", 0xff63c4ac), CASTERS("Shadow casters", 0xff63c4ac),
        HANDOFF("Post opaque", 0xff63c4ac), FINISH("Finish / handoff", 0xff63c4ac),
        SELECT("Planner · worker", 0xffffdb89), MESH("Mesh jobs · worker", 0xffffdb89),
        FINALIZE("Oculus finalize", 0xffbea5f7), OCCUPANCY("LPV occupancy", 0xffeda566),
        RF("RF prepare", 0xffeda566), COMPUTE("Iris dispatch", 0xffeda566),
        LPV_COMPUTE("LPV dispatch", 0xffeda566), LPV_RASTER("LPV draw", 0xffeda566),
        RF_COMPUTE("RF dispatch", 0xffeda566),
        LOD_GPU("Voxy inclusive"), DEPTH_GPU("Depth / stencil"), HIZ_GPU("Hi-Z mip chain"),
        TRAVERSE_GPU("Traversal"), BUILD_GPU("Build draw lists"), OPAQUE_GPU("Opaque pass"),
        TEMPORAL_GPU("Temporal pass"), TRANSLUCENT_GPU("Translucent pass"), CASTERS_GPU("Voxy casters"),
        SHADOW_GPU("Oculus shadows"), HANDOFF_GPU("Post opaque"), FINISH_GPU("Finish / handoff"),
        OCCUPANCY_GPU("LPV occupancy"), FLOOD_GPU("LPV propagation"), RF_GPU("RF prepare"),
        SKY("D   Sky / exposure", "deferred"), HISTORY("D1 Depth history", "deferred1"),
        CLOUDS("D2 Clouds / neutral", "deferred2"), DISTANT("D3 Far translucency", "deferred3"),
        BEHIND("C   Fog behind", "composite"), INPUTS("C1 AO / scatter", "composite1"),
        LIGHT("C2 Surface lighting", "composite2"), FOG("C3 Clouds / fog", "composite3"),
        COMBINE("C4 Scene combine", "composite4"), BOUNDS("C5 TAA bounds", "composite5"),
        RESOLVE("C6 Resolve / motion", "composite6"), BLOOM1("C7 Bloom 1", "composite7"),
        BLOOM2("C8 Bloom 2", "composite8"), BLOOM3("C9 Bloom 3", "composite9"),
        BLOOM4("C10 Bloom 4", "composite10"), BLOOM5("C11 Bloom 5", "composite11"),
        RAIN("C12 Rain / lens", "composite12"), GRADE("C13 Grading", "composite13"),
        OUTPUT("Final / motion blur", "final"), LPV_DISPATCH("Shadowcomp LPV", "shadowcomp"),
        SETUP("Setup compute", "setup"),
        OTHER_QUAD("Other fullscreen"), OTHER_COMPUTE("Other compute");
        final String label;
        final int color;
        final String program;
        final boolean gpu;
        Lane(String label, int color) {
            this.label = label;
            this.color = color;
            program = null;
            gpu = false;
        }
        Lane(String label) { this(label, null); }
        Lane(String label, String program) {
            this.label = label;
            this.program = program;
            color = 0xff9edcf7;
            gpu = true;
        }
        boolean always() { return this == TICK || this == LIMIT || this == WAIT || this == GC; }

        static Lane identify(String name) {
            if (name == null) return null;
            String pass = name.substring(name.lastIndexOf('/') + 1);
            for (Lane lane : values()) if (pass.equals(lane.program)) return lane;
            return null;
        }

        static Lane executed(boolean bliss, boolean compute, Lane lane) {
            if (!bliss || lane == null) return compute ? OTHER_COMPUTE : OTHER_QUAD;
            boolean dispatch = lane == LPV_DISPATCH || lane == SETUP;
            if (dispatch == compute) return lane;
            return compute ? OTHER_COMPUTE : OTHER_QUAD;
        }
    }
    static final FrameWindow window = new FrameWindow();
    private static final ThreadMXBean cpu = ManagementFactory.getThreadMXBean();
    private static final GarbageCollectorMXBean[] collectors = ManagementFactory.getGarbageCollectorMXBeans()
            .toArray(GarbageCollectorMXBean[]::new);
    private static long gcCount, gcMillis;
    private static void sampleGc() {
        long count = 0, millis = 0;
        for (var collector : collectors) {
            long collections = collector.getCollectionCount(), elapsed = collector.getCollectionTime();
            if (collections < 0 || elapsed < 0) {
                count = millis = -1;
                break;
            }
            count += collections;
            millis += elapsed;
        }
        if (frame != null) {
            boolean known = collectors.length > 0 && gcCount >= 0 && gcMillis >= 0;
            frame.garbageCollection(known ? count - gcCount : -1, millis - gcMillis);
        }
        gcCount = count;
        gcMillis = millis;
    }
    private static long nextId;
    private static Thread renderThread;
    private static int width, height;
    private static boolean paused, bliss;
    private static volatile Presentations presentations;
    private static final class Presentations {
        private int real, generated, repeated;
        private final List<FrameWindow.Present> events = new ArrayList<>();
        private final long since = System.nanoTime();
        private final long[] nanos = new long[Lane.values().length];
        private final int[] counts = new int[nanos.length];
        synchronized void background(Lane lane, long start, long end) {
            if (start < since) return;
            nanos[lane.ordinal()] += end - start;
            counts[lane.ordinal()]++;
        }
        synchronized void record(String kind, long time, long source, long submitted, long start) {
            if (time < since) return;
            switch (kind) {
                case "REAL" -> real++;
                case "GENERATED" -> generated++;
                case "REPEAT" -> repeated++;
                default -> { return; }
            }
            if (events.size() < 64) events.add(new FrameWindow.Present(kind, time, source, submitted, start));
        }
        synchronized void drain(Frame target) {
            target.real = real;
            target.generated = generated;
            target.repeated = repeated;
            target.events = List.copyOf(events);
            events.clear();
            real = generated = repeated = 0;
            for (Lane lane : BACKGROUND) {
                int index = lane.ordinal();
                if (counts[index] > 0) target.add(lane, nanos[index], counts[index]);
                nanos[index] = counts[index] = 0;
            }
        }
    }
    private static final Lane[] BACKGROUND = {Lane.ASYNC_SWAP, Lane.REST, Lane.SELECT, Lane.MESH};
    public static long backgroundStart() { return presentations == null ? 0 : System.nanoTime(); }
    public static void backgroundEnd(Lane lane, long start) {
        var current = presentations;
        if (start != 0 && current != null) current.background(lane, start, System.nanoTime());
    }
    public static void swapEnd(long start) {
        if (Thread.currentThread() == renderThread) finish(Lane.SWAP, start);
        else backgroundEnd(Lane.ASYNC_SWAP, start);
    }
    public static void presented(Object kind, long time, long source, long submitted, long start) {
        var current = presentations;
        if (current != null && kind instanceof Enum<?> value) current.record(value.name(), time, source, submitted, start);
    }
    public static void submitted(long start) { if (frame != null) frame.flowStart = start; }
    private static long cpuTime() {
        return cpu.isCurrentThreadCpuTimeSupported() ? cpu.getCurrentThreadCpuTime() : -1;
    }
    private static final GpuTimers timers = new GpuTimers(new GpuTimers.Clock() {
        public int create() { return glGenQueries(); }
        public boolean busy() { return glGetQueryi(GL_TIME_ELAPSED, GL_CURRENT_QUERY) != 0; }
        public void begin(int id) { glBeginQuery(GL_TIME_ELAPSED, id); }
        public void end() { glEndQuery(GL_TIME_ELAPSED); }
        public boolean ready(int id) { return glGetQueryObjecti(id, GL_QUERY_RESULT_AVAILABLE) != 0; }
        public long read(int id) { return glGetQueryObjectui64(id, GL_QUERY_RESULT); }
        public void delete(int id) { glDeleteQueries(id); }
    }, 512);
    private static final Map<Integer, Lane> programs = new HashMap<>();
    private static int programId;
    private static long context;
    private static boolean detail, supported;
    private static boolean irisUnavailable;
    private static Frame frame;
    private static boolean enabled;
    private static Object world;
    private static double x, y, z;
    private static float yaw, pitch;

    private FrameActivity() {}
    public static boolean enabled() { return enabled; }
    static boolean collecting() { return enabled || detail; }
    public static void toggle() {
        enabled = !enabled;
        if (!detail) clear();
        else if (window.frozen()) window.toggleFreeze();
    }
    static boolean detail() { return detail; }
    static boolean supported() { return supported; }
    static boolean bliss() { return bliss; }
    static boolean isBliss(boolean inUse, String pack) {
        return inUse && ("AuramBliss".equalsIgnoreCase(pack) || "AuramBliss.zip".equalsIgnoreCase(pack));
    }
    private static boolean activeBliss() {
        if (irisUnavailable) return false;
        try {
            return isBliss(IrisApi.getInstance().isShaderPackInUse(), Iris.getCurrentPackName());
        } catch (LinkageError unavailable) {
            irisUnavailable = true;
            return false;
        }
    }
    static void setDetail(boolean active) {
        if (detail == active) return;
        detail = active;
        clear();
    }
    static void disconnect() {
        enabled = detail = false;
        clear();
    }
    public static boolean reserveDebugTimer() {
        return frame == null || frame.reserveDebugTimer();
    }
    public static void clear() {
        frame = null;
        presentations = null;
        window.reset();
        timers.clear(context != 0 && context == GLFW.glfwGetCurrentContext());
        programId = 0;
        world = null;
    }
    public static void frameStart() {
        if (!collecting()) return;
        var mc = Minecraft.getInstance();
        int newWidth = mc.getWindow().getWidth(), newHeight = mc.getWindow().getHeight();
        boolean newBliss = activeBliss();
        long newContext = GLFW.glfwGetCurrentContext();
        if (mc.level != world || mc.isPaused() != paused || width != newWidth || height != newHeight
                || bliss != newBliss || context != newContext) clear();
        context = newContext;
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
        sampleGc();
        if (detail && supported) timers.poll(now);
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
            supported = context != 0 && (GL.getCapabilities().OpenGL33 || GL.getCapabilities().GL_ARB_timer_query)
                    && GL.getCapabilities().glBeginQuery != 0
                    && GL.getCapabilities().glGetQueryObjectui64v != 0;
        }
        x = pos.x; y = pos.y; z = pos.z;
        yaw = camera.getYRot(); pitch = camera.getXRot();
        frame = new Frame(++nextId, now, threadTime);
        frame.configuredCap = mc.options.framerateLimit().get();
        frame.vsync = mc.options.enableVsync().get();
        frame.timed = detail && supported;
        programId = 0;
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
        Lane lane = Lane.identify(name);
        if (lane == null) programs.remove(id);
        else programs.put(id, lane);
    }

    public static void forget(int id) { programs.remove(id); }
    public static void use(int id) { if (frame != null) programId = id; }
    public static boolean beginProgram(boolean compute) {
        if (frame == null) return false;
        Lane lane = Lane.executed(bliss, compute, programs.get(programId));
        programId = 0;
        return beginGpu(lane);
    }
    public static void dimensions() {
        if (frame == null) return;
        var target = Minecraft.getInstance().getMainRenderTarget();
        frame.renderWidth = target.width;
        frame.renderHeight = target.height;
    }
    public static void resident(int count) {
        if (frame != null && Thread.currentThread() == renderThread) frame.resident = count;
    }
    public static void targets(int count) {
        if (frame != null && Thread.currentThread() == renderThread) frame.targets = Math.max(0, frame.targets) + count;
    }
    public static void upload(long bytes) {
        if (frame != null && Thread.currentThread() == renderThread) {
            frame.uploads++;
            frame.uploadBytes += bytes;
        }
    }
    public static void draw() { if (frame != null && Thread.currentThread() == renderThread) frame.indirectDraws++; }
    public static boolean beginGpu(Lane lane) {
        if (frame == null || Thread.currentThread() != renderThread) return false;
        if (!frame.timed) {
            frame.add(lane, 0);
            return false;
        }
        return timers.begin(frame, lane);
    }
    public static void endGpu(boolean started) {
        if (started) timers.end();
    }
}
