package art.arcane.auramrender.client.performance;

import art.arcane.auramrender.client.performance.FrameActivity.Lane;
import art.arcane.auramrender.client.performance.FrameWindow.Sample;
import art.arcane.auramrender.client.performance.FrameWindow.Snapshot;
import com.google.gson.stream.JsonWriter;
import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.client.Minecraft;
import net.minecraftforge.fml.ModList;

import java.io.IOException;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.util.HashMap;
import java.util.Map;

final class FrameExport {
    private static final Lane[] LANES = Lane.values();
    private static volatile boolean saving;
    private static volatile String message;
    private static volatile long until;

    record Context(String renderer, int width, int height, boolean bliss, String timers, Map<String, String> versions) {}

    private FrameExport() {}

    static String status() {
        if (saving) return "Saving to debug/auram...";
        return System.nanoTime() < until ? message : null;
    }

    private static void notify(String result) {
        message = result;
        until = System.nanoTime() + 6_000_000_000L;
    }

    static void save(FrameWindow window) {
        if (saving) return;
        var snapshot = window.snapshot();
        if (snapshot == null || snapshot.renders() == 0) {
            notify("No completed world render yet");
            return;
        }
        int selected = window.selected() < 0 ? snapshot.worst() : window.selected();
        var mc = Minecraft.getInstance();
        Path directory = mc.gameDirectory.toPath().resolve("debug/auram");
        var versions = new HashMap<String, String>();
        for (String id : new String[]{"minecraft", "forge", "auramrender", "auram", "auramflow", "auramatmos",
                "voxy", "embeddium", "oculus", "auramphoton_compat", "gla", "livinghorizon", "mc2_interactivefoliage", "lightdust"}) {
            ModList.get().getModContainerById(id).ifPresent(mod -> versions.put(id, mod.getModInfo().getVersion().toString()));
        }
        var context = new Context(RenderSystem.getApiDescription(), mc.getWindow().getWidth(), mc.getWindow().getHeight(),
                FrameActivity.bliss(), !FrameActivity.detail() ? "off" : FrameActivity.supported() ? "elapsed" : "unsupported",
                Map.copyOf(versions));
        var worker = new Thread(() -> {
            String name = "frames-" + System.currentTimeMillis() + ".json";
            try {
                Files.createDirectories(directory);
                try (var output = Files.newBufferedWriter(directory.resolve(name), StandardOpenOption.CREATE_NEW)) {
                    write(output, snapshot, selected, context);
                }
                notify("Saved debug/auram/" + name);
            } catch (IOException | RuntimeException error) {
                notify("Export failed: " + error.getClass().getSimpleName());
            } finally {
                saving = false;
            }
        }, "Auram frame export");
        worker.setDaemon(true);
        saving = true;
        worker.start();
    }

    static void write(Writer output, Snapshot snapshot, int selected, Context context) throws IOException {
        var json = new JsonWriter(output);
        var frames = snapshot.timeline();
        long origin = frames.get(0).start();
        json.beginObject().name("schema").value(1).name("units").value("ns, percent, bytes, pixels, rates/s")
                .name("boundary").value("runTick start to next start; WORK = FRAME - WAIT")
                .name("statistics").value("sum calls per world render, mean and nearest-rank p95 on valid renders")
                .name("percentBasis").value("100 * lane ns / same render FRAME ns, before averaging; lanes overlap")
                .name("renderer").value(context.renderer).name("windowWidth").value(context.width)
                .name("windowHeight").value(context.height).name("auramBliss").value(context.bliss)
                .name("gpuTimers").value(context.timers).name("versions").beginObject();
        for (var version : context.versions.entrySet()) json.name(version.getKey()).value(version.getValue());
        json.endObject().name("renders").value(snapshot.renders()).name("durationNs").value(snapshot.duration())
                .name("fps").value(snapshot.rate(snapshot.renders())).name("truncated").value(snapshot.truncated())
                .name("realPerSecond").value(snapshot.rate(snapshot.real()))
                .name("generatedPerSecond").value(snapshot.rate(snapshot.generated()))
                .name("repeatedPerSecond").value(snapshot.rate(snapshot.repeated()))
                .name("worstBy").value("WORK").name("worstId").value(frames.get(snapshot.worst()).id())
                .name("selectedId").value(frames.get(selected).id()).name("lanes").beginObject();
        for (Lane lane : LANES) {
            var stats = snapshot.get(lane);
            json.name(lane.name()).beginObject().name("label").value(lane.label).name("clock").value(clock(lane));
            if (lane.program != null) json.name("program").value(lane.program);
            json.name("valid").value(stats.valid()).name("calls").value(stats.calls())
                    .name("pending").value(stats.pending()).name("invalid").value(stats.invalid())
                    .name("zero").value(stats.zero()).name("dropped").value(stats.dropped()).name("late").value(stats.late());
            if (stats.valid() > 0) json.name("meanNs").value(stats.mean()).name("p95Ns").value(stats.p95())
                    .name("meanPercent").value(stats.meanPercent()).name("p95Percent").value(stats.p95Percent());
            json.endObject();
        }
        json.endObject().name("frames").beginArray();
        var sources = new HashMap<Long, Long>();
        for (var sample : frames) {
            if (sample.flowStart() != 0 && sample.rendered()) sources.putIfAbsent(sample.flowStart(), sample.id());
            writeFrame(json, sample, origin, sources);
        }
        json.endArray().endObject();
        json.flush();
    }

    private static String clock(Lane lane) {
        return switch (lane) {
            case CPU -> "render-thread CPU";
            case SELECT, MESH -> "worker wall sum";
            case ASYNC_SWAP, REST -> "presenter wall sum";
            case GC -> "process GC counter delta";
            default -> lane.gpu ? "GL elapsed estimate" : "wall";
        };
    }

    private static void writeFrame(JsonWriter json, Sample sample, long origin, Map<Long, Long> sources) throws IOException {
        json.beginObject().name("id").value(sample.id()).name("offsetNs").value(sample.start() - origin)
                .name("rendered").value(sample.rendered()).name("width").value(sample.renderWidth())
                .name("height").value(sample.renderHeight()).name("configuredCap").value(sample.configuredCap())
                .name("limiterArgument").value(sample.cap()).name("vsync").value(sample.vsync())
                .name("moving").value(sample.moving()).name("turning").value(sample.turning()).name("wet").value(sample.wet())
                .name("uploads").value(sample.uploads()).name("uploadBytes").value(sample.uploadBytes())
                .name("indirectCalls").value(sample.indirectDraws());
        if (sample.resident() >= 0) json.name("resident").value(sample.resident());
        if (sample.targets() >= 0) json.name("planEntries").value(sample.targets());
        if (sample.flowStart() != 0) json.name("flowStartNs").value(sample.flowStart() - origin);
        json.name("real").value(sample.real()).name("generated").value(sample.generated()).name("repeated").value(sample.repeated())
                .name("omittedPresents").value(sample.real() + sample.generated() + sample.repeated() - sample.events().size())
                .name("presents").beginArray();
        for (var event : sample.events()) {
            json.beginObject().name("kind").value(event.kind()).name("offsetNs").value(event.time() - origin)
                    .name("flowSource").value(event.source()).name("sourceId").value(sources.get(event.renderStart()));
            if (event.submitted() != 0) json.name("readyNs").value(event.submitted() - origin);
            if (event.renderStart() != 0) json.name("renderStartNs").value(event.renderStart() - origin);
            json.endObject();
        }
        json.endArray().name("lanes").beginObject();
        for (Lane lane : LANES) {
            int index = lane.ordinal();
            if (sample.calls()[index] == 0 && !lane.always() && lane != Lane.CPU) continue;
            json.name(lane.name()).beginObject().name("calls").value(sample.calls()[index]).name("status").value(sample.status(lane));
            if (sample.valid(lane)) json.name("ns").value(sample.time(lane)).name("percent").value(sample.percent(lane));
            if (sample.invalid()[index] > 0) json.name("invalid").value(sample.invalid()[index]);
            if (sample.pending()[index] > 0) json.name("pending").value(sample.pending()[index]);
            if (sample.zero()[index] > 0) json.name("zero").value(sample.zero()[index]);
            if (sample.dropped()[index] > 0) json.name("dropped").value(sample.dropped()[index]);
            if (sample.late()[index] > 0) json.name("late").value(sample.late()[index]);
            json.endObject();
        }
        json.endObject().endObject();
    }
}
