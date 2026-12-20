package legacyconnector.v1_7_10.net.minecraft.client.renderer.entity;

import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation;

/** 1.7.10's ender dragon renderer (also the base of mod dragons): the dragon model and texture. */
public class RenderDragon extends RenderLiving {
    private static final ResourceLocation TEXTURE = new ResourceLocation("textures/entity/enderdragon/dragon.png");

    public RenderDragon() {
        super(new legacyconnector.v1_7_10.net.minecraft.client.model.ModelDragon(0.0F), 0.5F);
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        return TEXTURE;
    }
}
