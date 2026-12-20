package dev.modding.legacyconnector.core.glsl;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import java.nio.ByteBuffer;
import java.util.function.Predicate;
import org.joml.Matrix4f;
import org.joml.Vector3f;

/**
 * Applies legacy GL light color tinting to vertex buffers on Forge 1.20.1.
 */
public final class LightTint {
    private LightTint() {}

    private static Predicate<VertexFormat> armed;

    public static void arm(Predicate<VertexFormat> coreShaderDraws) {
        armed = coreShaderDraws;
    }

    public static void disarm(Predicate<VertexFormat> coreShaderDraws) {
        if (armed == coreShaderDraws) armed = null;
    }

    public static BufferBuilder.RenderedBuffer prepare(BufferBuilder.RenderedBuffer mesh) {
        Predicate<VertexFormat> test = armed;
        if (test == null || mesh == null || GameLights.isDefault()) return mesh;
        if (test.test(mesh.drawState().format())) apply(mesh);
        return mesh;
    }

    public static void apply(BufferBuilder.RenderedBuffer mesh) {
        if (mesh == null || GameLights.isDefault()) return;
        VertexFormat format = mesh.drawState().format();
        int color = elementOffset(format, DefaultVertexFormat.ELEMENT_COLOR);
        int normal = elementOffset(format, DefaultVertexFormat.ELEMENT_NORMAL);
        if (color < 0 || normal < 0) return;
        Vector3f[] game = RenderSystem.shaderLightDirections;
        if (game == null || game[0] == null || game[1] == null) return;
        Matrix4f modelView = RenderSystem.getModelViewMatrix();
        GameLights.State s = GameLights.current();
        Vector3f d0 = s.direction(0, modelView), d1 = s.direction(1, modelView);
        scale(mesh.vertexBuffer(), mesh.drawState().vertexCount(), format.getVertexSize(), color, normal,
                game[0], game[1], d0 == null ? game[0] : d0, d1 == null ? game[1] : d1, s);
    }

    static int elementOffset(VertexFormat format, VertexFormatElement element) {
        var elements = format.getElements();
        int idx = elements.indexOf(element);
        return idx < 0 ? -1 : format.getOffset(idx);
    }

    static void scale(ByteBuffer buf, int count, int stride, int color, int normal, Vector3f g0, Vector3f g1, Vector3f l0, Vector3f l1,
            GameLights.State s) {
        float[] f = new float[3];
        for (int v = 0; v < count; v++) {
            int base = v * stride;
            float nx = buf.get(base + normal) / 127.0F, ny = buf.get(base + normal + 1) / 127.0F, nz = buf.get(base + normal + 2) / 127.0F;
            factor(nx, ny, nz, g0, g1, l0, l1, s, f);
            for (int c = 0; c < 3; c++) {
                int i = base + color + c;
                buf.put(i, (byte) Math.min(255, Math.round((buf.get(i) & 0xFF) * f[c])));
            }
        }
    }

    static void factor(float nx, float ny, float nz, Vector3f g0, Vector3f g1, Vector3f l0, Vector3f l1, GameLights.State s, float[] out) {
        float game = Math.min(1.0F, GameLights.MODEL_AMBIENT + GameLights.DIFFUSE * (lambert(g0, nx, ny, nz) + lambert(g1, nx, ny, nz)));
        float a0 = lambert(l0, nx, ny, nz), a1 = lambert(l1, nx, ny, nz);
        float[] amb = s.ambientSum(), d0 = s.diffuse(0), d1 = s.diffuse(1);
        for (int c = 0; c < 3; c++) out[c] = Math.min(1.0F, amb[c] + d0[c] * a0 + d1[c] * a1) / game;
    }

    private static float lambert(Vector3f l, float nx, float ny, float nz) {
        return Math.max(0.0F, l.x * nx + l.y * ny + l.z * nz);
    }
}
