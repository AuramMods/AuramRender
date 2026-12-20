package art.arcane.auramrender.client.foliage;

import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.PalettedContainerRO;

public final class BiomeRefresh {
    private BiomeRefresh() { }

    public static PalettedContainerRO<?>[] capture(LevelChunkSection[] sections) {
        var previous = new PalettedContainerRO<?>[sections.length];
        for (int index = 0; index < sections.length; index++) {
            previous[index] = sections[index].getBiomes();
        }
        return previous;
    }

    public static boolean unchanged(PalettedContainerRO<?>[] previous, LevelChunkSection[] sections) {
        if (previous.length != sections.length) return false;
        for (int index = 0; index < sections.length; index++) {
            if (!sameCells(previous[index], sections[index].getBiomes())) return false;
        }
        return true;
    }

    static boolean sameCells(PalettedContainerRO<?> previous, PalettedContainerRO<?> current) {
        if (previous == current) return false;
        for (int quartY = 0; quartY < 4; quartY++) {
            for (int quartZ = 0; quartZ < 4; quartZ++) {
                for (int quartX = 0; quartX < 4; quartX++) {
                    if (previous.get(quartX, quartY, quartZ) != current.get(quartX, quartY, quartZ)) return false;
                }
            }
        }
        return true;
    }
}
