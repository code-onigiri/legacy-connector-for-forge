package legacyconnector.v1_12_2.net.minecraft.client.renderer.entity;

import legacyconnector.v1_12_2.net.minecraft.client.renderer.GlStateManager;
import legacyconnector.v1_12_2.net.minecraft.entity.item.EntityPainting;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;
import dev.modding.legacyconnector.v1_12_2.client.LegacyEntityRenderer1122;
import dev.modding.legacyconnector.v1_12_2.client.PaintingDraw1122;
import dev.modding.legacyconnector.v1_12_2.entity.Host1122;

/**
 * 1.12.2 painting renderer. A painting of the world is drawn by the modern renderer; a mod's own one, or one made only to be drawn (a tile
 * entity renderer keeps an EntityPainting it made before a world was open and sets its art per tile), shows the art of that name.
 */
public class RenderPainting extends Render<EntityPainting> {
    public RenderPainting(RenderManager renderManagerIn) {
        super(renderManagerIn);
    }

    @Override
    public void doRender(EntityPainting entity, double x, double y, double z, float entityYaw, float partialTicks) {
        if (entity.mcc$entity != null && !(entity.mcc$entity instanceof Host1122)) {
            LegacyEntityRenderer1122.drawModern(entity.mcc$entity, x, y, z, entityYaw, partialTicks);
            return;
        }
        GlStateManager.pushMatrix();
        GlStateManager.translate(x, y, z);
        GlStateManager.rotate(180.0F - entityYaw, 0.0F, 1.0F, 0.0F);
        PaintingDraw1122.draw(EntityPainting.mcc$get$art(entity).mcc$variant());
        GlStateManager.popMatrix();
        super.doRender(entity, x, y, z, entityYaw, partialTicks);
    }

    @Override
    protected ResourceLocation getEntityTexture(EntityPainting entity) {
        return new ResourceLocation("textures/atlas/paintings.png");
    }
}
