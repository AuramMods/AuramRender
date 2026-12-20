package art.arcane.auramrender.client.performance;

import art.arcane.auramrender.AuramRender;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.RenderGuiEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import org.lwjgl.glfw.GLFW;

import java.util.Locale;

import static art.arcane.auramrender.client.performance.FrameActivity.Lane;
import static art.arcane.auramrender.client.performance.FrameActivity.Lane.*;

@Mod.EventBusSubscriber(modid = AuramRender.MODID, value = Dist.CLIENT)
public final class ActivityHud {
    private record Page(String title, Lane... rows) {}
    private static final Page[] PAGES = {
            new Page("Frame", WORK, FRAME, WAIT, CPU, TICK, GAME, WORLD, LOD, SHADOW, SWAP, LOD_GPU, LIGHT, FOG),
            new Page("Present", WORK, FRAME, LIMIT, WAIT, BLIT, PRESENT, FLIP, QUEUE, FLOW, ACQUIRE, SUBMIT, SWAP, ASYNC_SWAP, REST),
            new Page("World", WORLD, TERRAIN, UPLOAD, LOD, SHADOW, PARTICLES, ATLAS, VAPOR, WEATHER, FLOOD),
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
    private static final int WIDTH = 302;
    private static int page;
    private static FrameWindow.Snapshot last;
    private static String title, subtitle, note;
    private static String[][] rows;

    private ActivityHud() {}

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
        if (key == GLFW.GLFW_KEY_UP) {
            if (!repeat) FrameActivity.toggleDetail();
            last = null;
            return true;
        }
        if (key != GLFW.GLFW_KEY_LEFT && key != GLFW.GLFW_KEY_RIGHT) return false;
        if (!repeat) {
            page = Math.floorMod(page + (key == GLFW.GLFW_KEY_RIGHT ? 1 : -1), PAGES.length);
            last = null;
        }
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
        int height = 81 + current.rows.length * 11;
        float fit = Math.min(1f, Math.min(graphics.guiWidth() / (float) WIDTH, graphics.guiHeight() / (float) (height + 46)));
        graphics.pose().pushPose();
        graphics.pose().scale(fit, fit, 1);
        graphics.pose().translate(0, 46, 0);
        try { graphics.drawManaged(() -> draw(graphics, current, height)); }
        finally { graphics.pose().popPose(); }
    }

    private static void update(FrameWindow.Snapshot snapshot, Page current) {
        title = fmt("%s  %d/%d     %.1f FPS    %d renders%s", current.title, page + 1, PAGES.length,
                snapshot.rate(snapshot.renders()), snapshot.renders(), snapshot.truncated() ? "  limited" :
                        snapshot.duration() < 4_800_000_000L ? "  warming" : "");
        subtitle = snapshot.real() + snapshot.generated() + snapshot.repeated() == 0 ?
                fmt("%.1f s   |   No Flow presents observed", snapshot.duration() / 1e9) :
                fmt("%.1f s   |   Presents/s   %.1f real   %.1f gen   %.1f repeat", snapshot.duration() / 1e9,
                snapshot.rate(snapshot.real()), snapshot.rate(snapshot.generated()), snapshot.rate(snapshot.repeated()));
        rows = new String[current.rows.length][];
        note = "Budget ms   30: 33.33   60: 16.67   240: 4.17";
        if (current.rows[0] == LOD || current.rows[0] == LOD_GPU) {
            long draws = 0, uploads = 0, bytes = 0;
            int resident = -1, targets = -1;
            for (var sample : snapshot.timeline()) {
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
        for (int index = 0; index < current.rows.length; index++) {
            var stats = snapshot.get(current.rows[index]);
            String missing = stats.late() > 0 ? "late" : stats.zero() > 0 ? "zero!" : stats.invalid() > 0 ? "n/a" : stats.dropped() > 0 ? "drop" :
                    stats.pending() > 0 ? "wait" : stats.calls() > 0 || current.rows[index] == CPU ? "n/a" : "-";
            rows[index] = new String[]{stats.valid() == 0 ? missing : millis(stats.mean()),
                    stats.valid() == 0 ? "-" : millis(stats.p95()), Integer.toString(stats.calls()),
                    stats.valid() + (stats.invalid() + stats.zero() + stats.dropped() > 0 ? "!" : stats.pending() > 0 ? "+" : "")};
        }
    }

    private static String fmt(String format, Object... args) { return String.format(Locale.ROOT, format, args); }
    private static String millis(double nanos) { return fmt("%.2f", nanos / 1e6); }

    private static void draw(GuiGraphics graphics, Page current, int height) {
        var font = Minecraft.getInstance().font;
        graphics.fill(3, 3, WIDTH - 3, height - 3, 0xe510151d);
        graphics.drawString(font, title, 9, 8, 0xf1f7ff);
        graphics.drawString(font, subtitle, 9, 20, 0xb9c8d9);
        graphics.fill(4, 31, WIDTH - 4, 42, 0xff253548);
        row(graphics, 33, "ms / render", new String[]{"Mean", "p95", "Calls", "Valid"}, 0xdce8f9);
        int top = 45;
        for (int index = 0; index < rows.length; index++, top += 11) {
            var lane = current.rows[index];
            row(graphics, top, (lane.gpu ? "~ " : "") + lane.label, rows[index], lane.color);
        }
        graphics.drawString(font, note, 9, top, 0xa4b4c7);
        graphics.drawString(font, "F3 + Left/Right: page    Up: GPU " + (!FrameActivity.detail() ? "OFF" : FrameActivity.supported() ? "ON" : "N/A"), 9, top + 11, 0xc5d5e6);
        graphics.drawString(font, "~ GL estimate    + pending    ! incomplete", 9, top + 22, 0xb9c8d9);
    }

    private static void row(GuiGraphics graphics, int top, String label, String[] values, int color) {
        var font = Minecraft.getInstance().font;
        graphics.drawString(font, label, 9, top, color);
        for (int column = 0; column < values.length; column++) {
            String value = values[column];
            graphics.drawString(font, value, 164 + 43 * column - font.width(value), top, column < 2 ? 0xf0f5ff : 0xb9c8d9);
        }
    }
}
