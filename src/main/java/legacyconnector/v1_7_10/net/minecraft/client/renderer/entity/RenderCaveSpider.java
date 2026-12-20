package legacyconnector.v1_7_10.net.minecraft.client.renderer.entity;

import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase;
import legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation;
import legacyconnector.v1_7_10.org.lwjgl.opengl.GL11;

/** 1.7.10's cave spider renderer: the spider at 0.7 times the size with the cave spider texture. */
public class RenderCaveSpider extends RenderSpider {
    private static final ResourceLocation CAVE_SPIDER = new ResourceLocation("textures/entity/spider/cave_spider.png");

    public RenderCaveSpider() {
        this.shadowSize *= 0.7F;
    }

    @Override
    protected void preRenderCallback(EntityLivingBase entity, float partialTicks) {
        GL11.glScalef(0.7F, 0.7F, 0.7F);
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        return CAVE_SPIDER;
    }
}
