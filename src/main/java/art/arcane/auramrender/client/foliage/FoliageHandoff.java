package art.arcane.auramrender.client.foliage;

import net.minecraft.core.SectionPos;

public final class FoliageHandoff {
    private static final ThreadLocal<Long> UPLOADED = new ThreadLocal<>();

    private FoliageHandoff() { }

    public static void rebuildTerrain(int sectionX, int sectionY, int sectionZ, Runnable rebuild) {
        Long previous = UPLOADED.get();
        UPLOADED.set(SectionPos.asLong(sectionX, sectionY, sectionZ));
        try {
            rebuild.run();
        } finally {
            if (previous == null) UPLOADED.remove();
            else UPLOADED.set(previous);
        }
    }

    public static boolean isEcho(int sectionX, int sectionY, int sectionZ) {
        Long uploaded = UPLOADED.get();
        return uploaded != null && uploaded == SectionPos.asLong(sectionX, sectionY, sectionZ);
    }
}
