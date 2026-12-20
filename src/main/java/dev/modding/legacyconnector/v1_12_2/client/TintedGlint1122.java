package dev.modding.legacyconnector.v1_12_2.client;

import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.io.IOException;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.ShaderInstance;
import net.minecraft.client.renderer.entity.ItemRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.client.event.RegisterShadersEvent;

/**
 * Tinted enchantment glint render types for 1.12.2 coremods on Forge 1.20.1.
 */
public final class TintedGlint1122 extends RenderType {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("LegacyConnector/Render");

    private static volatile ShaderInstance shader;
    private static volatile boolean registered;

    private TintedGlint1122(String name, VertexFormat format, VertexFormat.Mode mode, int size, boolean crumbling, boolean sort, Runnable setup, Runnable clear) {
        super(name, format, mode, size, crumbling, sort, setup, clear);
    }

    private static final ShaderStateShard TINTED_SHADER = new ShaderStateShard(() -> {
        ShaderInstance current = shader;
        return current != null ? current : GameRenderer.getRendertypeGlintShader();
    });

    private static RenderType copy(String name, ResourceLocation texture, TexturingStateShard texturing, OutputStateShard output) {
        CompositeState.CompositeStateBuilder state = CompositeState.builder()
                .setShaderState(TINTED_SHADER)
                .setTextureState(new TextureStateShard(texture, true, false))
                .setWriteMaskState(COLOR_WRITE)
                .setCullState(NO_CULL)
                .setDepthTestState(EQUAL_DEPTH_TEST)
                .setTransparencyState(GLINT_TRANSPARENCY)
                .setTexturingState(texturing);
        if (output != null) state.setOutputState(output);
        return create(name, DefaultVertexFormat.POSITION_TEX_COLOR, VertexFormat.Mode.QUADS, 1536, false, false, state.createCompositeState(false));
    }

    private static final RenderType GLINT = copy("legacyconnector_tinted_glint", ItemRenderer.ENCHANTED_GLINT_ITEM, GLINT_TEXTURING, null);
    private static final RenderType GLINT_TRANSLUCENT = copy("legacyconnector_tinted_glint_translucent", ItemRenderer.ENCHANTED_GLINT_ITEM, GLINT_TEXTURING,
            ITEM_ENTITY_TARGET);
    private static final RenderType ENTITY_GLINT = copy("legacyconnector_tinted_entity_glint", ItemRenderer.ENCHANTED_GLINT_ENTITY, ENTITY_GLINT_TEXTURING,
            ITEM_ENTITY_TARGET);
    private static final RenderType ENTITY_GLINT_DIRECT = copy("legacyconnector_tinted_entity_glint_direct", ItemRenderer.ENCHANTED_GLINT_ENTITY,
            ENTITY_GLINT_TEXTURING, null);

    private static RenderType counterpart(RenderType type) {
        if (type == RenderType.glint()) return GLINT;
        if (type == RenderType.glintTranslucent()) return GLINT_TRANSLUCENT;
        if (type == RenderType.entityGlint()) return ENTITY_GLINT;
        if (type == RenderType.entityGlintDirect()) return ENTITY_GLINT_DIRECT;
        return null;
    }

    public static RenderType tinted(RenderType type, MultiBufferSource source) {
        if (!registered || shader == null || source == null) return null;
        RenderType copy = counterpart(type);
        if (copy == null) return null;
        var buffers = net.minecraft.client.Minecraft.getInstance().renderBuffers();
        if (source != buffers.bufferSource() && source != buffers.outlineBufferSource()) return null;
        if (Boolean.TRUE.equals(dev.modding.legacyconnector.compat.IrisState.shaderPackInUse())) return null;
        return copy;
    }

    public static void endBatch(MultiBufferSource.BufferSource source, RenderType type) {
        if (!registered || source == null) return;
        RenderType copy = counterpart(type);
        if (copy != null) source.endBatch(copy);
    }

    public static VertexConsumer consumer(VertexConsumer delegate, int argb) {
        return new Tint(delegate, argb);
    }

    static void registerShader(RegisterShadersEvent event) {
        shader = null;
        try {
            event.registerShader(new ShaderInstance(event.getResourceProvider(), new ResourceLocation("legacyconnector", "tinted_glint"),
                    DefaultVertexFormat.POSITION_TEX_COLOR), loaded -> shader = loaded);
        } catch (IOException | RuntimeException e) {
            LOG.warn("Could not load the tinted glint shader; coremod glint colours stay vanilla", e);
        }
    }

    private static final class Tint implements VertexConsumer {
        private final VertexConsumer delegate;
        private final int r, g, b, a;

        Tint(VertexConsumer delegate, int argb) {
            this.delegate = delegate;
            this.a = (argb >>> 24) & 0xFF;
            this.r = (argb >>> 16) & 0xFF;
            this.g = (argb >>> 8) & 0xFF;
            this.b = argb & 0xFF;
        }

        @Override
        public VertexConsumer vertex(double x, double y, double z) {
            delegate.vertex(x, y, z);
            return this;
        }

        @Override
        public VertexConsumer color(int r, int g, int b, int a) {
            delegate.color(this.r, this.g, this.b, this.a);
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
            delegate.normal(x, y, z);
            return this;
        }

        @Override
        public void endVertex() {
            delegate.endVertex();
        }

        @Override
        public void defaultColor(int r, int g, int b, int a) {
            delegate.defaultColor(this.r, this.g, this.b, this.a);
        }

        @Override
        public void unsetDefaultColor() {
            delegate.unsetDefaultColor();
        }
    }
}
