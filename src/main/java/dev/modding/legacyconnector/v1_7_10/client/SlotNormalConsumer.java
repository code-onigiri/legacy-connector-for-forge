package dev.modding.legacyconnector.v1_7_10.client;

import com.mojang.blaze3d.vertex.VertexConsumer;

/** Surfaces of a legacy item in a slot receive the brightness of the old slot lights. */
final class SlotNormalConsumer implements VertexConsumer {
    private final VertexConsumer delegate;
    private final SlotLight light;
    private final boolean lit;

    SlotNormalConsumer(VertexConsumer delegate, SlotLight light, boolean lit) {
        this.delegate = delegate;
        this.light = light;
        this.lit = lit;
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
        delegate.uv(u, v);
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
        if (lit) light.lit(delegate, x, y, z);
        else light.unlit(delegate);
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
