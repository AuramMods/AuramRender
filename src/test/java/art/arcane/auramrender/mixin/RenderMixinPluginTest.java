package art.arcane.auramrender.mixin;

import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

public class RenderMixinPluginTest {
    @Test
    public void cacheIsOptInAndDoesNotDisableOtherModelHooks() {
        String property = "auram.staticModelCache";
        String previous = System.clearProperty(property);
        var plugin = new RenderMixinPlugin();
        String prefix = "art.arcane.auramrender.mixin.clientmodel.";
        try {
            for (String mode : List.of("default", "on", "verify", "off", "true")) {
                if (!mode.equals("default")) System.setProperty(property, mode);
                for (String hook : List.of("StaticElementsMixin", "StaticFaceBakeryMixin")) {
                    assertEquals(mode, mode.equals("on") || mode.equals("verify"),
                            plugin.shouldApplyMixin("unused", prefix + hook));
                }
                assertTrue(plugin.shouldApplyMixin("unused", prefix + "ModelManagerMixin"));
            }
        } finally {
            if (previous == null) System.clearProperty(property);
            else System.setProperty(property, previous);
        }
    }
}
