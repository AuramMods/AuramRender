package art.arcane.auramrender.tweak;

import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

import java.io.IOException;
import java.nio.file.Files;
import java.util.List;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class FastAnimationsTest {
    @Rule public final TemporaryFolder folder = new TemporaryFolder();

    @Test
    public void missingEmptyOrInvalidSettingsLeaveFastAnimationsOff() throws IOException {
        var path = folder.getRoot().toPath().resolve("fast-anim.json");
        assertFalse(FastAnimations.Settings.read(path));
        assertFalse(Files.exists(path));
        for (String json : List.of("", "null", "{}", "{", "{\"enabled\":false}")) {
            Files.writeString(path, json);
            assertFalse(json, FastAnimations.Settings.read(path));
        }
    }

    @Test
    public void existingEnabledSettingsStillWork() throws IOException {
        var path = folder.newFile("fast-anim.json").toPath();
        Files.writeString(path, "{\"enabled\":true,\"other\":42}");
        assertTrue(FastAnimations.Settings.read(path));
    }
}
