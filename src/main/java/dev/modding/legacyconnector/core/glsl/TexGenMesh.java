package dev.modding.legacyconnector.core.glsl;

import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.nio.ByteBuffer;
import java.util.function.Function;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * Generates texture coordinates on the CPU for {@code glTexGen} / texture matrix draws on Forge 1.20.1.
 */
public final class TexGenMesh {
    private TexGenMesh() {}

    private static Function<VertexFormat, Matrix4f[]> armed;

    public static void arm(Function<VertexFormat, Matrix4f[]> projection) {
        armed = projection;
    }

    public static void disarm(Function<VertexFormat, Matrix4f[]> projection) {
        if (armed == projection) armed = null;
    }

    public static BufferBuilder.RenderedBuffer prepare(BufferBuilder.RenderedBuffer mesh) {
        Function<VertexFormat, Matrix4f[]> f = armed;
        if (f == null || mesh == null) return mesh;
        BufferBuilder.DrawState state = mesh.drawState();
        VertexFormat format = state.format();
        int pos = LightTint.elementOffset(format, DefaultVertexFormat.ELEMENT_POSITION);
        int uv = LightTint.elementOffset(format, DefaultVertexFormat.ELEMENT_UV0);
        if (pos < 0 || uv < 0) return mesh;
        Matrix4f[] p = f.apply(format);
        if (p == null) return mesh;
        generate(mesh.vertexBuffer(), state.vertexCount(), format.getVertexSize(), pos, uv, p[0], p[1]);
        return mesh;
    }

    static void generate(ByteBuffer buf, int count, int stride, int pos, int uv, Matrix4f a, Matrix4f b) {
        Vector4f out = new Vector4f(), tmp = new Vector4f();
        for (int v = 0; v < count; v++) {
            int base = v * stride;
            project(buf.getFloat(base + uv), buf.getFloat(base + uv + 4), buf.getFloat(base + pos), buf.getFloat(base + pos + 4),
                    buf.getFloat(base + pos + 8), a, b, out, tmp);
            buf.putFloat(base + uv, out.x);
            buf.putFloat(base + uv + 4, out.y);
        }
    }

    static void project(float u, float v, float x, float y, float z, Matrix4f a, Matrix4f b, Vector4f out, Vector4f tmp) {
        a.transform(tmp.set(u, v, 0.0F, 1.0F), out);
        b.transform(tmp.set(x, y, z, 1.0F));
        out.add(tmp);
        if (out.w != 0.0F) {
            out.x /= out.w;
            out.y /= out.w;
        }
    }
}
