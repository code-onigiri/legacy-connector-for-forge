package legacyconnector.v1_7_10.net.minecraft.client.renderer.entity;

import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation;

/** 1.7.10's snow golem renderer (also the base of mod snowmen): the snowman model and texture. */
public class RenderSnowMan extends RenderLiving {
    private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/snow_golem.png");

    public RenderSnowMan() {
        super(new legacyconnector.v1_7_10.net.minecraft.client.model.ModelSnowMan(), 0.5F);
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        return TEXTURE;
    }
}
