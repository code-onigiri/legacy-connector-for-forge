package legacyconnector.v1_7_10.net.minecraft.client.renderer.entity;

import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation;

/** 1.7.10's iron golem renderer (also the base of mod golems): the golem model and texture. */
public class RenderIronGolem extends RenderLiving {
    private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/iron_golem/iron_golem.png");

    public RenderIronGolem() {
        super(new legacyconnector.v1_7_10.net.minecraft.client.model.ModelIronGolem(), 0.5F);
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        return TEXTURE;
    }
}
