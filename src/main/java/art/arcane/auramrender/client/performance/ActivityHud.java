package art.arcane.auramrender.client.performance;

import art.arcane.auramrender.AuramRender;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.StringArgumentType;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ClientPlayerNetworkEvent;
import net.minecraftforge.client.event.RegisterClientCommandsEvent;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;
import java.util.function.Consumer;

import static art.arcane.auramrender.client.performance.FrameActivity.Lane;
import static art.arcane.auramrender.client.performance.FrameActivity.Lane.*;

@Mod.EventBusSubscriber(modid = AuramRender.MODID, value = Dist.CLIENT)
public final class ActivityHud {
    private record Page(String title, Lane... rows) {}
    private static final Page[] PAGES = {
            new Page("Frame", WORK, WAIT, CPU, TICK, GAME, WORLD, LOD, SHADOW, SWAP, LOD_GPU, LIGHT, FOG),
            new Page("Present", WORK, LIMIT, WAIT, BLIT, PRESENT, FLIP, QUEUE, FLOW, ACQUIRE, SUBMIT, SWAP, ASYNC_SWAP, REST),
            new Page("World", WORLD, TERRAIN, UPLOAD, LOD, SHADOW, PARTICLES, ATLAS, VAPOR, WEATHER, FLOOD,
                    FOLIAGE, WIND, HORIZON, GC),
            new Page("Voxy host", LOD, PIPELINE, PRIMARY, CAPTURE, UPDATE, TRAVERSE, DEPTH, HIZ, COVERAGE, BUILD, COMMIT, SELECT, MESH),
            new Page("Voxy draws", LOD, PRE_PIPELINE, PIPELINE, POST_PIPELINE, STREAM, BAKERY, OPAQUE,
                    TEMPORAL, TRANSLUCENT, CASTERS, HANDOFF, FINISH, FINALIZE),
            new Page("Voxy GL ~", LOD_GPU, DEPTH_GPU, HIZ_GPU, TRAVERSE_GPU, BUILD_GPU, OPAQUE_GPU, TEMPORAL_GPU,
                    TRANSLUCENT_GPU, CASTERS_GPU, HANDOFF_GPU, FINISH_GPU),
            new Page("Bliss GL ~", SKY, HISTORY, CLOUDS, DISTANT, BEHIND, INPUTS, LIGHT, FOG, COMBINE, BOUNDS, RESOLVE),
            new Page("Post GL ~", BLOOM1, BLOOM2, BLOOM3, BLOOM4, BLOOM5, RAIN, GRADE, OUTPUT, OTHER_QUAD),
            new Page("Light + GL ~", SHADOW, SHADOW_GPU, OCCUPANCY, OCCUPANCY_GPU, FLOOD, FLOOD_GPU, RF, RF_GPU,
                    LPV_COMPUTE, LPV_RASTER, RF_COMPUTE, COMPUTE, LPV_DISPATCH, SETUP, OTHER_COMPUTE)
    };
    private static final int WIDTH = 320;
    private static int page;
    private static FrameWindow.Snapshot last;
    private static String title, subtitle, note;
    private static String legend;
    private static boolean single;
    private static String[][] rows;

    private ActivityHud() {}

    @SubscribeEvent
    public static void commands(RegisterClientCommandsEvent event) {
        register(event.getDispatcher(), message -> Minecraft.getInstance().gui.getChat().addMessage(Component.literal(message)));
    }

    static void register(CommandDispatcher<CommandSourceStack> dispatcher, Consumer<String> feedback) {
        var usage = Commands.argument("usage", StringArgumentType.greedyString()).executes(context -> {
            feedback.accept("Usage: /auram gpubench [on|off|toggle]");
            return 0;
        }).build();
        dispatcher.register(Commands.literal("auram").then(Commands.literal("gpubench")
                .executes(context -> bench(!FrameActivity.detail(), feedback))
                .then(Commands.literal("toggle").executes(context -> bench(!FrameActivity.detail(), feedback)).then(usage))
                .then(Commands.literal("on").executes(context -> bench(true, feedback)).then(usage))
                .then(Commands.literal("off").executes(context -> bench(false, feedback)).then(usage))
                .then(usage)));
    }

    private static int bench(boolean active, Consumer<String> feedback) {
        FrameActivity.setDetail(active);
        last = null;
        feedback.accept(active ? "GPU bench ON until disconnect. F3+Y shows results. Timers can lower FPS."
                : "GPU bench OFF. Detailed timers stopped.");
        return 1;
    }

    @SubscribeEvent
    public static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        FrameActivity.disconnect();
        last = null;
        page = 0;
    }

    public static boolean key(int key, boolean repeat) {
        if (key == GLFW.GLFW_KEY_Y) {
            if (!repeat) {
                FrameActivity.toggle();
                page = 0;
                last = null;
            }
            return true;
        }
        if (!FrameActivity.enabled()) return false;
        var window = FrameActivity.window;
        Runnable action = switch (key) {
            case GLFW.GLFW_KEY_LEFT -> () -> page = Math.floorMod(page - 1, PAGES.length);
            case GLFW.GLFW_KEY_RIGHT -> () -> page = (page + 1) % PAGES.length;
            case GLFW.GLFW_KEY_UP -> () -> FrameActivity.setDetail(!FrameActivity.detail());
            case GLFW.GLFW_KEY_DOWN -> window::toggleFreeze;
            case GLFW.GLFW_KEY_HOME -> window::selectWorst;
            case GLFW.GLFW_KEY_PAGE_UP -> () -> window.step(-1);
            case GLFW.GLFW_KEY_PAGE_DOWN -> () -> window.step(1);
            case GLFW.GLFW_KEY_ENTER -> () -> FrameExport.save(window);
            default -> null;
        };
        if (action == null) return false;
        if (!repeat) { action.run(); last = null; }
        return true;
    }

    @SubscribeEvent
    public static void render(RenderGuiEvent.Post event) {
        if (!FrameActivity.enabled() || Minecraft.getInstance().level == null) return;
        var snapshot = FrameActivity.window.snapshot();
        if (snapshot == null) return;
        var current = PAGES[page];
        if (last != snapshot) {
            update(snapshot, current);
            last = snapshot;
        }
        var graphics = event.getGuiGraphics();
        int height = 93 + current.rows.length * 11;
        float fit = Math.min(1f, Math.min(graphics.guiWidth() / (float) WIDTH, graphics.guiHeight() / (float) (height + 46)));
        graphics.pose().pushPose();
        graphics.pose().scale(fit, fit, 1);
        graphics.pose().translate(0, 46, 0);
        try { graphics.drawManaged(() -> draw(graphics, current, height)); }
        finally { graphics.pose().popPose(); }
    }

    private static void update(FrameWindow.Snapshot snapshot, Page current) {
        var window = FrameActivity.window;
        single = window.selected() >= 0;
        var selected = single ? snapshot.timeline().get(window.selected()) : null;
        String heading = current.title + "  " + (page + 1) + "/" + PAGES.length + "   ";
        title = heading + fmt("%.1f FPS   %d renders%s", snapshot.rate(snapshot.renders()), snapshot.renders(),
                window.frozen() ? "  FROZEN" : snapshot.truncated() ? "  limited" :
                snapshot.duration() < 4_800_000_000L ? "  warming" : "");
        subtitle = snapshot.real() + snapshot.generated() + snapshot.repeated() == 0 ?
                fmt("%.1f s   |   No Flow presents observed", snapshot.duration() / 1e9) :
                fmt("%.1f s   |   Presents/s   %.1f real   %.1f gen   %.1f repeat", snapshot.duration() / 1e9,
                snapshot.rate(snapshot.real()), snapshot.rate(snapshot.generated()), snapshot.rate(snapshot.repeated()));
        rows = new String[current.rows.length][];
        note = "100% = one frame including cap wait. Rows overlap.";
        if (single) {
            title = heading + "FROZEN  #" + selected.id() + (window.selected() == snapshot.worst() ? "   Worst work" : "");
            subtitle = fmt("%s    Presents: %d real   %d gen   %d repeat", selected.turning() ? "Turning" :
                    selected.moving() ? "Moving" : "Still", selected.real(), selected.generated(), selected.repeated());
            note = fmt("#%d vs %.1f s mean   |   %dx%d   %s", selected.id(), snapshot.duration() / 1e9,
                    selected.renderWidth(), selected.renderHeight(), selected.cap() == 0 ? "No limiter" : "Cap " + selected.cap());
        }
        if (current.rows[0] == LOD || current.rows[0] == LOD_GPU) {
            long draws = 0, uploads = 0, bytes = 0;
            int resident = -1, targets = -1;
            for (var sample : single ? java.util.List.of(selected) : snapshot.timeline()) {
                if (!sample.rendered()) continue;
                draws += sample.indirectDraws();
                uploads += sample.uploads();
                bytes += sample.uploadBytes();
                if (sample.resident() >= 0) resident = sample.resident();
                if (sample.targets() >= 0) targets = sample.targets();
            }
            subtitle = fmt("%d indirect calls   %d uploads   %.1f KiB", draws, uploads, bytes / 1024.0);
            note = "Last resident: " + (resident < 0 ? "-" : resident) + "    Plan entries: " + (targets < 0 ? "-" : targets);
        }
        int late = 0, drops = 0, pending = 0, bad = 0;
        for (int index = 0; index < current.rows.length; index++) {
            var lane = current.rows[index];
            var stats = snapshot.get(lane);
            int slot = lane.ordinal();
            if (lane.gpu) {
                late += single ? selected.late()[slot] : stats.late();
                drops += single ? selected.dropped()[slot] : stats.dropped();
                pending += single ? selected.pending()[slot] : stats.pending();
                bad += single ? selected.invalid()[slot] + selected.zero()[slot] : stats.invalid() + stats.zero();
            }
            if (single) {
                String state = switch (selected.status(lane)) {
                    case "inactive" -> "-";
                    case "unavailable" -> "n/a";
                    case "counted" -> "count";
                    default -> selected.status(lane);
                };
                rows[index] = new String[]{selected.valid(lane) ? percent(selected.percent(lane)) : "-",
                        stats.valid() == 0 ? "-" : percent(stats.meanPercent()), Integer.toString(selected.calls()[slot]), state};
                continue;
            }
            String missing = stats.late() > 0 ? "late" : stats.zero() > 0 ? "zero!" : stats.invalid() > 0 ? "n/a" : stats.dropped() > 0 ? "drop" :
                    stats.pending() > 0 ? "wait" : lane.gpu && stats.calls() > 0 ? "count" :
                    stats.calls() > 0 || lane == CPU ? "n/a" : "-";
            rows[index] = new String[]{stats.valid() == 0 ? missing : percent(stats.meanPercent()),
                    stats.valid() == 0 ? "-" : percent(stats.p95Percent()), Integer.toString(stats.calls()),
                    stats.valid() + (stats.invalid() + stats.zero() + stats.dropped() > 0 ? "!" : stats.pending() > 0 ? "+" : "")};
        }
        legend = !FrameActivity.detail() ? "GPU timers off. Use /auram gpubench or F3 + Up" :
                !FrameActivity.supported() ? "GPU timers unavailable. Draw counts only." :
                bad + pending + drops == 0 ? "~ GL estimates and worker sums can exceed 100%" :
                fmt("~ GL: %d bad!   %d pending+   %d drop (%d late)", bad, pending, drops, late);
    }

    private static String fmt(String format, Object... args) { return String.format(Locale.ROOT, format, args); }
    static String percent(double share) {
        if (share > 0 && share < 0.1) return "<0.1%";
        return share >= 1000 ? ">999%" : fmt("%.1f%%", share);
    }

    private static void draw(GuiGraphics graphics, Page current, int height) {
        var font = Minecraft.getInstance().font;
        graphics.fill(3, 3, WIDTH - 3, height - 3, 0xe510151d);
        graphics.drawString(font, title, 9, 8, 0xf1f7ff);
        graphics.drawString(font, subtitle, 9, 20, 0xb9c8d9);
        graphics.fill(4, 31, WIDTH - 4, 42, 0xff253548);
        if (single) row(graphics, 33, "% of frame", new String[]{"Frame", "Mean", "Calls", "State"}, 0xdce8f9);
        else row(graphics, 33, "% of frame", new String[]{"Mean", "p95", "Calls", "Valid"}, 0xdce8f9);
        int top = 45;
        for (int index = 0; index < rows.length; index++, top += 11) {
            var lane = current.rows[index];
            row(graphics, top, (lane.gpu ? "~ " : "") + lane.label, rows[index], lane.color);
        }
        String status = FrameExport.status();
        graphics.drawString(font, status == null ? note : status, 9, top, status == null ? 0xa4b4c7 : 0x80efd1);
        graphics.drawString(font, legend, 9, top + 11, 0xb9c8d9);
        String gpu = !FrameActivity.detail() ? "OFF" : FrameActivity.supported() ? "ON" : "N/A";
        graphics.drawString(font, "F3 + Left/Right: page    Up: GPU " + gpu + "    Down: " +
                (FrameActivity.window.frozen() ? "resume" : "freeze"), 9, top + 22, 0xc5d5e6);
        graphics.drawString(font, "F3 + Home: worst work   PgUp/Dn: frame   Enter: save", 9, top + 33, 0xc5d5e6);
    }

    private static void row(GuiGraphics graphics, int top, String label, String[] values, int color) {
        var font = Minecraft.getInstance().font;
        graphics.drawString(font, label, 9, top, color);
        for (int column = 0; column < values.length; column++) {
            String value = values[column];
            graphics.drawString(font, value, 177 + 44 * column - font.width(value), top, column < 2 ? 0xf0f5ff : 0xb9c8d9);
        }
    }
}
