package art.arcane.auramrender.client.foliage;

import org.junit.Test;

import java.util.concurrent.CompletableFuture;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertThrows;
import static org.junit.Assert.assertTrue;

public class FoliageHandoffTest {
    @Test
    public void onlyIgnoresTheUploadedSectionOnTheCallingThread() {
        FoliageHandoff.rebuildTerrain(-16, -4, 8, () -> {
            assertTrue(FoliageHandoff.isEcho(-16, -4, 8));
            assertFalse(FoliageHandoff.isEcho(-15, -4, 8));
            assertFalse(FoliageHandoff.isEcho(-16, -3, 8));
            assertFalse(FoliageHandoff.isEcho(-16, -4, 9));
            assertFalse(CompletableFuture.supplyAsync(() -> FoliageHandoff.isEcho(-16, -4, 8)).join());
        });
        assertFalse(FoliageHandoff.isEcho(-16, -4, 8));
    }

    @Test
    public void restoresNestedHandoffsEvenOnFailure() {
        assertThrows(IllegalStateException.class, () -> FoliageHandoff.rebuildTerrain(0, 0, 0, () -> {
            FoliageHandoff.rebuildTerrain(1, 1, 1, () -> {
                assertFalse(FoliageHandoff.isEcho(0, 0, 0));
                assertTrue(FoliageHandoff.isEcho(1, 1, 1));
            });
            assertTrue(FoliageHandoff.isEcho(0, 0, 0));
            throw new IllegalStateException();
        }));
        assertFalse(FoliageHandoff.isEcho(0, 0, 0));
    }
}
