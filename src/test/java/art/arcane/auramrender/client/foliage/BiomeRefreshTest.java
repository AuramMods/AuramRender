package art.arcane.auramrender.client.foliage;

import net.minecraft.core.IdMapper;
import net.minecraft.world.level.chunk.PalettedContainer;
import org.junit.Test;

import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

public class BiomeRefreshTest {
    private final Object plains = new Object();
    private final Object forest = new Object();

    private PalettedContainer<Object> palette(Object initial) {
        var registry = new IdMapper<>();
        registry.add(plains);
        registry.add(forest);
        return new PalettedContainer<>(registry, initial, PalettedContainer.Strategy.SECTION_BIOMES);
    }

    @Test
    public void checksEveryQuartEvenWhenThePaletteEntriesMatch() {
        var previous = palette(plains);
        var current = palette(plains);
        assertTrue(BiomeRefresh.sameCells(previous, current));
        for (int cell = 0; cell < 64; cell++) {
            int quartX = cell & 3, quartY = cell >> 4, quartZ = (cell >> 2) & 3;
            current.set(quartX, quartY, quartZ, forest);
            assertFalse(BiomeRefresh.sameCells(previous, current));
            previous.set(quartX, quartY, quartZ, forest);
            assertTrue(BiomeRefresh.sameCells(previous, current));
        }
        assertTrue(BiomeRefresh.sameCells(previous, palette(forest)));
    }

    @Test
    public void requiresIndependentEvidenceAfterThePacketRead() {
        var inPlace = palette(plains);
        assertFalse(BiomeRefresh.sameCells(inPlace, inPlace));
    }
}
