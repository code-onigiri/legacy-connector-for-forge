package dev.modding.legacyconnector.v1_12_2.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import dev.modding.legacyconnector.v1_7_10.client.RenderContext;

/** A 1.12.2 painting without a modern entity behind it, drawn at the legacy matrix as the game draws its paintings (one unit = one block). */
public final class PaintingDraw1122 {
    private static final float DEPTH = 0.03125F;

    private PaintingDraw1122() {}

    /** @param variant the modern painting variant's id; an unknown one draws nothing */
    public static void draw(ResourceLocation variant) {
        PoseStack pose = RenderContext.pose();
        var buffers = RenderContext.buffers();
        Minecraft mc = Minecraft.getInstance();
        if (pose == null || buffers == null || mc == null || mc.level == null) return;
        var painting = mc.level.registryAccess().registryOrThrow(Registries.PAINTING_VARIANT).get(variant);
        if (painting == null) return;
        TextureAtlasSprite front = mc.getPaintingTextures().get(painting);
        TextureAtlasSprite back = mc.getPaintingTextures().getBackSprite();
        var out = new Quads(pose.last(), buffers.getBuffer(RenderType.entitySolid(back.atlasLocation())), RenderContext.vertexLight());
        float x = painting.getWidth() / 2.0F;
        float y = painting.getHeight() / 2.0F;
        out.normal(0, 0, -1).at(x, -y, -DEPTH, front, 0, 1).at(-x, -y, -DEPTH, front, 1, 1).at(-x, y, -DEPTH, front, 1, 0).at(x, y, -DEPTH, front, 0, 0);
        // the frame's sprite is one block wide: the back and the edges repeat it per block, as the game does
        for (int i = 0; i < painting.getWidth(); i++) {
            float x0 = i - x, x1 = x0 + 1;
            for (int j = 0; j < painting.getHeight(); j++) {
                float y0 = j - y, y1 = y0 + 1;
                out.normal(0, 0, 1).at(x1, y1, DEPTH, back, 1, 0).at(x0, y1, DEPTH, back, 0, 0).at(x0, y0, DEPTH, back, 0, 1).at(x1, y0, DEPTH, back, 1, 1);
            }
            out.normal(0, 1, 0).at(x1, y, -DEPTH, back, 0, 0).at(x0, y, -DEPTH, back, 1, 0).at(x0, y, DEPTH, back, 1, 0.0625F).at(x1, y, DEPTH, back, 0, 0.0625F);
            out.normal(0, -1, 0).at(x1, -y, DEPTH, back, 0, 0).at(x0, -y, DEPTH, back, 1, 0).at(x0, -y, -DEPTH, back, 1, 0.0625F).at(x1, -y, -DEPTH, back, 0, 0.0625F);
        }
        for (int j = 0; j < painting.getHeight(); j++) {
            float y0 = j - y, y1 = y0 + 1;
            out.normal(1, 0, 0).at(x, y1, DEPTH, back, 0.0625F, 0).at(x, y0, DEPTH, back, 0.0625F, 1).at(x, y0, -DEPTH, back, 0, 1).at(x, y1, -DEPTH, back, 0, 0);
            out.normal(-1, 0, 0).at(-x, y1, -DEPTH, back, 0.0625F, 0).at(-x, y0, -DEPTH, back, 0.0625F, 1).at(-x, y0, DEPTH, back, 0, 1).at(-x, y1, DEPTH, back, 0, 0);
        }
    }

    private static final class Quads {
        private final PoseStack.Pose pose;
        private final VertexConsumer consumer;
        private final int light;
        private float nx, ny, nz;

        Quads(PoseStack.Pose pose, VertexConsumer consumer, int light) {
            this.pose = pose;
            this.consumer = consumer;
            this.light = light;
        }

        Quads normal(float x, float y, float z) {
            nx = x;
            ny = y;
            nz = z;
            return this;
        }

        Quads at(float x, float y, float z, TextureAtlasSprite sprite, float u, float v) {
            consumer.vertex(pose.pose(), x, y, z).color(-1).uv(sprite.getU(u), sprite.getV(v)).overlayCoords(OverlayTexture.NO_OVERLAY).uv2(light)
                    .normal(pose.normal(), nx, ny, nz).endVertex();
            return this;
        }
    }
}
