package legacyconnector.v1_7_10.net.minecraft.client.renderer.entity;

import legacyconnector.v1_7_10.net.minecraft.client.model.ModelMagmaCube;
import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase;
import legacyconnector.v1_7_10.net.minecraft.entity.monster.EntitySlime;
import legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation;
import legacyconnector.v1_7_10.org.lwjgl.opengl.GL11;

/** 1.7.10's magma cube renderer (also the base of mod cubes): the sliced cube, scaled by size and squished while it jumps. */
public class RenderMagmaCube extends RenderLiving {
    private static final ResourceLocation MAGMA_CUBE = new ResourceLocation("textures/entity/slime/magmacube.png");

    public RenderMagmaCube() {
        super(new ModelMagmaCube(), 0.25F);
    }

    @Override
    protected void preRenderCallback(EntityLivingBase entity, float partialTicks) {
        if (!(entity instanceof EntitySlime cube)) return;
        float size = cube.getSlimeSize();
        float f = ModelMagmaCube.squish(cube, partialTicks) / (size * 0.5F + 1.0F);
        float inv = 1.0F / (f + 1.0F);
        GL11.glScalef(inv * size, 1.0F / inv * size, inv * size);
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        return MAGMA_CUBE;
    }
}
