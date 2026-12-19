package art.arcane.auramrender.tweak;

import com.google.gson.Gson;
import com.google.gson.JsonParseException;
import com.mojang.logging.LogUtils;
import net.minecraftforge.fml.loading.FMLPaths;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;

public final class FastAnimations {
    private static final boolean ENABLED = Settings.read(FMLPaths.CONFIGDIR.get().resolve("auram/fast-anim.json"));

    private FastAnimations() {
    }

    public static boolean enabled() {
        return ENABLED;
    }

    static final class Settings {
        private boolean enabled;

        static boolean read(Path config) {
            try (var reader = Files.newBufferedReader(config)) {
                Settings settings = new Gson().fromJson(reader, Settings.class);
                return settings != null && settings.enabled;
            } catch (NoSuchFileException ignored) {
                return false;
            } catch (IOException | JsonParseException error) {
                LogUtils.getLogger().warn("Could not read {}", config, error);
                return false;
            }
        }
    }
}
