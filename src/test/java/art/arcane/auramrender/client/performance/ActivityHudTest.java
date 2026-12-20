package art.arcane.auramrender.client.performance;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.CommandSourceStack;
import org.junit.After;
import org.junit.Test;
import org.lwjgl.glfw.GLFW;
import java.util.ArrayList;
import static org.junit.Assert.*;

public class ActivityHudTest {
    private final CommandDispatcher<CommandSourceStack> dispatcher = new CommandDispatcher<>();
    private final ArrayList<String> feedback = new ArrayList<>();

    @After public void reset() { ActivityHud.logout(null); }

    @Test public void commandsAndKeysShareOneSessionAcrossHudToggles() throws Exception {
        ActivityHud.register(dispatcher, feedback::add);
        assertFalse(FrameActivity.collecting());
        assertEquals(1, dispatcher.execute("auram gpubench", null));
        assertTrue(feedback.get(0).contains("ON"));
        assertTrue(FrameActivity.collecting());
        assertFalse(FrameActivity.enabled());
        FrameActivity.window.complete(new FrameWindow.Frame(1, 1, 0), 100, 0);
        var snapshot = FrameActivity.window.snapshot();
        assertNotNull(snapshot);
        dispatcher.execute("auram gpubench on", null);
        assertTrue(ActivityHud.key(GLFW.GLFW_KEY_Y, false));
        assertTrue(FrameActivity.enabled());
        assertSame(snapshot, FrameActivity.window.snapshot());
        assertTrue(ActivityHud.key(GLFW.GLFW_KEY_Y, false));
        assertFalse(FrameActivity.enabled());
        assertSame(snapshot, FrameActivity.window.snapshot());
        dispatcher.execute("auram gpubench off", null);
        assertFalse(FrameActivity.collecting());
        assertNull(FrameActivity.window.snapshot());
        ActivityHud.key(GLFW.GLFW_KEY_Y, false);
        assertFalse(FrameActivity.detail());
        ActivityHud.key(GLFW.GLFW_KEY_UP, false);
        assertTrue(FrameActivity.detail());
        dispatcher.execute("auram gpubench toggle", null);
        assertFalse(FrameActivity.detail());
        assertTrue(FrameActivity.collecting());
        dispatcher.execute("auram gpubench on", null);
        FrameActivity.clear();
        assertTrue(FrameActivity.detail());
        ActivityHud.logout(null);
        assertFalse(FrameActivity.collecting());
        assertFalse(FrameActivity.enabled());
    }

    @Test public void catchesInvalidBenchArgumentsButLeavesOtherAuramCommandsAlone() throws Exception {
        ActivityHud.register(dispatcher, feedback::add);
        assertEquals(0, dispatcher.execute("auram gpubench oops", null));
        assertEquals(0, dispatcher.execute("auram gpubench on extra", null));
        assertFalse(FrameActivity.collecting());
        assertEquals(2, feedback.size());
        assertThrows(CommandSyntaxException.class, () -> dispatcher.execute("auram unrelated", null));
    }

    @Test public void formatsSharesInFixedWidthCells() {
        assertEquals("0.0%", ActivityHud.percent(0));
        assertEquals("<0.1%", ActivityHud.percent(0.03));
        assertEquals("15.0%", ActivityHud.percent(15));
        assertEquals("120.5%", ActivityHud.percent(120.49));
        assertEquals(">999%", ActivityHud.percent(1500));
    }
}
