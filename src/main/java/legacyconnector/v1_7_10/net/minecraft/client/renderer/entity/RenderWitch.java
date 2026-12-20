package legacyconnector.v1_7_10.net.minecraft.client.renderer.entity;

import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation;

/** 1.7.10's witch renderer (also the base of mod witches): the witch model and texture. */
public class RenderWitch extends RenderLiving {
    private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/witch.png");

    public RenderWitch() {
        super(new legacyconnector.v1_7_10.net.minecraft.client.model.ModelWitch(0.0F), 0.5F);
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        return TEXTURE;
    }
}
