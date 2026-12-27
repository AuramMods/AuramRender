package art.arcane.auramrender.client.foliage;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.ByteBuffer;

// MC2 2.3.0 uses private nested classes for both sides of Region.patch.
// Resolve once. Never retain a reference to a native buffer across calls.
public final class GrassRegion {
    private final Field sections, uploaded, data, stride;
    private final Method patch;

    public GrassRegion(Class<?> region) throws ReflectiveOperationException {
        sections = region.getDeclaredField("sections");
        uploaded = region.getDeclaredField("uploadedSections");
        Class<?> section = sections.getType().componentType();
        data = section.getDeclaredField("data");
        stride = section.getDeclaredField("stride");
        patch = region.getDeclaredMethod("patch", int.class, section);
        for (Field field : new Field[]{sections, uploaded, data, stride}) field.setAccessible(true);
        patch.setAccessible(true);
    }

    public boolean relight(ClientLevel level, Object region, int slot, int offset) throws ReflectiveOperationException {
        Object section = ((Object[]) sections.get(region))[slot];
        if (section == null || section != ((Object[]) uploaded.get(region))[slot]) return false;
        GrassLighting lighting = ((Mesh) section).auram$lighting();
        if (lighting == null) return false;
        ByteBuffer vertices = (ByteBuffer) data.get(section);
        int step = stride.getInt(section);
        if (step < 4 || offset < 0 || offset + 4 > step || vertices.position() != 0
                || vertices.remaining() % step != 0 || !lighting.complete(vertices.remaining() / step)) return false;
        return !lighting.update(vertices, step, offset, (plant, pos) ->
                LevelRenderer.getLightColor(level, level.getBlockState(plant), pos))
                || (boolean) patch.invoke(region, slot, section);
    }

    public interface Mesh {
        GrassLighting auram$lighting();
        void auram$lighting(GrassLighting lighting);
    }
}
