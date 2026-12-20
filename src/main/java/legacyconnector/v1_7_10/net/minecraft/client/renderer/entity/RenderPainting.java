package legacyconnector.v1_7_10.net.minecraft.client.renderer.entity;

import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation;

/**
 * 1.7.10's painting renderer. 1.7.10's painting sheet is gone (modern paintings are separate sprites with their own variants), so
 * a painting is drawn by the modern renderer of the entity behind it; a mod painting the layer hosts draws nothing here.
 */
public class RenderPainting extends Render {
    @Override
    public void doRender(Entity entity, double x, double y, double z, float yaw, float partialTicks) {
        RenderModernEntity.INSTANCE.doRender(entity, x, y, z, yaw, partialTicks);
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        return null;
    }
}
