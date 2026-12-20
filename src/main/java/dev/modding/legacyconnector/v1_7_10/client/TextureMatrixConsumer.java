package dev.modding.legacyconnector.v1_7_10.client;

import com.mojang.blaze3d.vertex.VertexConsumer;
import org.joml.Matrix4f;
import org.joml.Vector4f;

/**
 * Applies the legacy texture matrix ({@code glMatrixMode(GL_TEXTURE)} with translate/scale) to the texture coordinates of model boxes.
 */
final class TextureMatrixConsumer implements VertexConsumer {
    private final VertexConsumer delegate;
    private final Matrix4f matrix;
    private final Vector4f uv = new Vector4f();

    TextureMatrixConsumer(VertexConsumer delegate, Matrix4f matrix) {
        this.delegate = delegate;
        this.matrix = new Matrix4f(matrix);
    }

    @Override
    public VertexConsumer vertex(double x, double y, double z) {
        delegate.vertex(x, y, z);
        return this;
    }

    @Override
    public VertexConsumer color(int r, int g, int b, int a) {
        delegate.color(r, g, b, a);
        return this;
    }

    @Override
    public VertexConsumer uv(float u, float v) {
        matrix.transform(uv.set(u, v, 0F, 1F));
        delegate.uv(uv.x, uv.y);
        return this;
    }

    @Override
    public VertexConsumer overlayCoords(int u, int v) {
        delegate.overlayCoords(u, v);
        return this;
    }

    @Override
    public VertexConsumer uv2(int u, int v) {
        delegate.uv2(u, v);
        return this;
    }

    @Override
    public VertexConsumer normal(float x, float y, float z) {
        delegate.normal(x, y, z);
        return this;
    }

    @Override
    public void endVertex() {
        delegate.endVertex();
    }

    @Override
    public void defaultColor(int r, int g, int b, int a) {
        delegate.defaultColor(r, g, b, a);
    }

    @Override
    public void unsetDefaultColor() {
        delegate.unsetDefaultColor();
    }
}
