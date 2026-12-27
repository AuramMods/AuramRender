package art.arcane.auramrender.mixin;

import net.minecraftforge.fml.ModList;
import net.minecraftforge.fml.loading.LoadingModList;
import org.junit.Test;

import java.util.List;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNull;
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

    @Test
    public void contactHooksNeedBothFoliageMods() {
        for (String hook : List.of("SwayRedrawMixin", "FoliageSplitAccess")) {
            String name = "art.arcane.auramrender.mixin.foliage." + hook;
            assertFalse(RenderMixinPlugin.shouldApplyMixin("unused", name, "sway"::equals));
            assertFalse(RenderMixinPlugin.shouldApplyMixin("unused", name, "mc2_interactivefoliage"::equals));
            assertTrue(RenderMixinPlugin.shouldApplyMixin("unused", name, List.of("sway", "mc2_interactivefoliage")::contains));
        }
    }

    @Test
    public void lightHooksRequireBothMc2AndLucent() {
        for (String hook : List.of("LucentRedrawMixin", "GrassSectionMixin", "GrassLightMixin", "GrassQuadMixin", "GrassWriterMixin")) {
            String name = "art.arcane.auramrender.mixin.foliage." + hook;
            assertFalse(RenderMixinPlugin.shouldApplyMixin("unused", name, "lucent"::equals));
            assertFalse(RenderMixinPlugin.shouldApplyMixin("unused", name, "mc2_interactivefoliage"::equals));
            assertTrue(RenderMixinPlugin.shouldApplyMixin("unused", name, List.of("lucent", "mc2_interactivefoliage")::contains));
        }
    }

    @Test
    public void pacingHookIsDisabledWhenIxerisIsLoaded() {
        String pacing = "art.arcane.auramrender.mixin.performance.PacingMixin";
        assertTrue(RenderMixinPlugin.shouldApplyMixin("unused", pacing, id -> false));
        assertFalse(RenderMixinPlugin.shouldApplyMixin("unused", pacing, id -> id.equals("ixeris")));
    }

    /** Mixin asks while the game is still being put together. Forge has only found the mods then, not built its ModList. */
    @Test
    public void pacingHookCanBeDecidedBeforeForgeBuildsItsModList() {
        LoadingModList.of(List.of(), List.of(), null);
        assertNull(ModList.get());
        assertTrue(new RenderMixinPlugin().shouldApplyMixin("unused", "art.arcane.auramrender.mixin.performance.PacingMixin"));
    }
}
