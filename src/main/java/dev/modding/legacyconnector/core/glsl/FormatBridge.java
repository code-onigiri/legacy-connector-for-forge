package dev.modding.legacyconnector.core.glsl;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexFormatElement;
import java.nio.ByteBuffer;
import net.minecraft.client.renderer.ShaderInstance;

/**
 * Bridges mismatched vertex formats between a legacy render type and the bound core shader on Forge 1.20.1.
 */
public final class FormatBridge {
    private FormatBridge() {}

    static final int NO_OVERLAY = 10 << 16, FULL_BRIGHT = 240 | 240 << 16;
    private static VertexFormat armed;

    public static void arm(VertexFormat format) {
        armed = format;
    }

    public static void disarm(VertexFormat format) {
        if (armed == format) armed = null;
    }

    public static BufferBuilder.RenderedBuffer prepare(BufferBuilder.RenderedBuffer mesh) {
        VertexFormat legacy = armed;
        if (legacy == null || mesh == null) return mesh;
        BufferBuilder.DrawState state = mesh.drawState();
        VertexFormat from = state.format();
        ShaderInstance shader = RenderSystem.getShader();
        if (shader == null || !carries(from, legacy)) return mesh;
        VertexFormat to = shader.getVertexFormat();
        if (to == null || to == from) return mesh;
        if (!state.sequentialIndex() && state.mode() != VertexFormat.Mode.QUADS) return mesh;
        int posFrom = LightTint.elementOffset(from, DefaultVertexFormat.ELEMENT_POSITION);
        int posTo = LightTint.elementOffset(to, DefaultVertexFormat.ELEMENT_POSITION);
        if (posFrom < 0 || posTo < 0) return mesh;
        BufferBuilder.RenderedBuffer copy = rebuild(mesh, from, to);
        if (copy == null) return mesh;
        mesh.release();
        if (LightTint.elementOffset(to, DefaultVertexFormat.ELEMENT_UV1) >= 0) LightTint.apply(copy);
        return copy;
    }

    static boolean carries(VertexFormat mesh, VertexFormat legacy) {
        if (mesh == legacy) return true;
        var elems = mesh.getElements();
        for (VertexFormatElement e : legacy.getElements()) {
            if (!elems.contains(e)) return false;
        }
        return true;
    }

    private static BufferBuilder.RenderedBuffer rebuild(BufferBuilder.RenderedBuffer mesh, VertexFormat from, VertexFormat to) {
        BufferBuilder.DrawState state = mesh.drawState();
        int n = state.vertexCount();
        if (n <= 0) return null;
        int stride = from.getVertexSize();
        ByteBuffer src = mesh.vertexBuffer();
        int posOff = LightTint.elementOffset(from, DefaultVertexFormat.ELEMENT_POSITION);
        int colOff = LightTint.elementOffset(from, DefaultVertexFormat.ELEMENT_COLOR);
        int uv0Off = LightTint.elementOffset(from, DefaultVertexFormat.ELEMENT_UV0);
        int uv1Off = LightTint.elementOffset(from, DefaultVertexFormat.ELEMENT_UV1);
        int uv2Off = LightTint.elementOffset(from, DefaultVertexFormat.ELEMENT_UV2);
        int normOff = LightTint.elementOffset(from, DefaultVertexFormat.ELEMENT_NORMAL);

        boolean needCol = LightTint.elementOffset(to, DefaultVertexFormat.ELEMENT_COLOR) >= 0;
        boolean needUv0 = LightTint.elementOffset(to, DefaultVertexFormat.ELEMENT_UV0) >= 0;
        boolean needUv1 = LightTint.elementOffset(to, DefaultVertexFormat.ELEMENT_UV1) >= 0;
        boolean needUv2 = LightTint.elementOffset(to, DefaultVertexFormat.ELEMENT_UV2) >= 0;
        boolean needNorm = LightTint.elementOffset(to, DefaultVertexFormat.ELEMENT_NORMAL) >= 0;

        BufferBuilder b = new BufferBuilder(Math.max(256, n * to.getVertexSize()));
        b.begin(state.mode(), to);
        for (int i = 0; i < n; i++) {
            int base = i * stride;
            b.vertex(src.getFloat(base + posOff), src.getFloat(base + posOff + 4), src.getFloat(base + posOff + 8));
            if (needCol) {
                if (colOff >= 0) {
                    b.color(src.get(base + colOff) & 0xFF, src.get(base + colOff + 1) & 0xFF,
                            src.get(base + colOff + 2) & 0xFF, src.get(base + colOff + 3) & 0xFF);
                } else {
                    b.color(255, 255, 255, 255);
                }
            }
            if (needUv0) {
                if (uv0Off >= 0) b.uv(src.getFloat(base + uv0Off), src.getFloat(base + uv0Off + 4));
                else b.uv(0.0F, 0.0F);
            }
            if (needUv1) {
                int ov = uv1Off >= 0 ? src.getInt(base + uv1Off) : NO_OVERLAY;
                b.overlayCoords(ov & 0xFFFF, (ov >>> 16) & 0xFFFF);
            }
            if (needUv2) {
                int lm = uv2Off >= 0 ? src.getInt(base + uv2Off) : FULL_BRIGHT;
                b.uv2(lm & 0xFFFF, (lm >>> 16) & 0xFFFF);
            }
            if (needNorm) {
                if (normOff >= 0) b.normal(src.get(base + normOff) / 127.0F, src.get(base + normOff + 1) / 127.0F, src.get(base + normOff + 2) / 127.0F);
                else b.normal(0.0F, 1.0F, 0.0F);
            }
            b.endVertex();
        }
        return b.end();
    }
}
