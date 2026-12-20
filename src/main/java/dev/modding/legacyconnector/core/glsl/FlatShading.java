package dev.modding.legacyconnector.core.glsl;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.nio.ByteBuffer;

/**
 * Emulates GL 1.x flat shading ({@code glShadeModel(GL_FLAT)}) in-place for independent primitives on Forge 1.20.1.
 */
public final class FlatShading {
    private FlatShading() {}

    private static boolean armed;

    public static void arm(boolean flat) {
        armed = flat;
    }

    public static boolean armed() {
        return armed;
    }

    public static BufferBuilder.RenderedBuffer prepare(BufferBuilder.RenderedBuffer mesh) {
        if (!armed || mesh == null) return mesh;
        BufferBuilder.DrawState state = mesh.drawState();
        VertexFormat format = state.format();
        int color = LightTint.elementOffset(format, DefaultVertexFormat.ELEMENT_COLOR);
        int normal = LightTint.elementOffset(format, DefaultVertexFormat.ELEMENT_NORMAL);
        if (color < 0 && normal < 0) return mesh;
        apply(mesh.vertexBuffer(), state.vertexCount(), format.getVertexSize(), color, normal, state.mode());
        return mesh;
    }

    static int[] layout(VertexFormat.Mode mode) {
        return switch (mode) {
            case QUADS, LINES -> new int[] {4, 3};
            case TRIANGLES -> new int[] {3, 2};
            case DEBUG_LINES -> new int[] {2, 1};
            case LINE_STRIP, DEBUG_LINE_STRIP, TRIANGLE_STRIP, TRIANGLE_FAN -> null;
        };
    }

    static void apply(ByteBuffer buf, int vertexCount, int stride, int colorOffset, int normalOffset, VertexFormat.Mode mode) {
        int[] lay = layout(mode);
        if (lay == null) return;
        int perPrim = lay[0], provoking = lay[1];
        for (int start = 0; start + perPrim <= vertexCount; start += perPrim) {
            int src = (start + provoking) * stride;
            int col = colorOffset >= 0 ? buf.getInt(src + colorOffset) : 0;
            byte nx = normalOffset >= 0 ? buf.get(src + normalOffset) : 0;
            byte ny = normalOffset >= 0 ? buf.get(src + normalOffset + 1) : 0;
            byte nz = normalOffset >= 0 ? buf.get(src + normalOffset + 2) : 0;
            for (int i = 0; i < perPrim; i++) {
                if (i == provoking) continue;
                int dst = (start + i) * stride;
                if (colorOffset >= 0) buf.putInt(dst + colorOffset, col);
                if (normalOffset >= 0) {
                    buf.put(dst + normalOffset, nx);
                    buf.put(dst + normalOffset + 1, ny);
                    buf.put(dst + normalOffset + 2, nz);
                }
            }
        }
    }
}
