package legacyconnector.v1_7_10.net.minecraft.client.renderer.entity;

import legacyconnector.v1_7_10.net.minecraft.client.renderer.Tessellator;
import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.entity.item.EntityXPOrb;
import legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation;
import legacyconnector.v1_7_10.org.lwjgl.opengl.GL11;

/** 1.7.10's experience orb renderer (also the base of mod orbs): the orb's size frame as a camera-facing sprite, pulsing green. */
public class RenderXPOrb extends Render {
    private static final ResourceLocation ORBS = new ResourceLocation("textures/entity/experience_orb.png");

    public RenderXPOrb() {
        this.shadowSize = 0.15F;
        this.shadowOpaque = 0.75F;
    }

    @Override
    public void doRender(Entity entity, double x, double y, double z, float yaw, float partialTicks) {
        if (!(entity instanceof EntityXPOrb orb)) return;
        GL11.glPushMatrix();
        GL11.glTranslatef((float) x, (float) y, (float) z);
        bindEntityTexture(orb);
        int frame = orb.getTextureByXP();
        float u0 = (frame % 4 * 16) / 64.0F;
        float u1 = (frame % 4 * 16 + 16) / 64.0F;
        float v0 = (frame / 4 * 16) / 64.0F;
        float v1 = (frame / 4 * 16 + 16) / 64.0F;
        float phase = (Entity.mcc$get$ticksExisted(orb) + partialTicks) / 2.0F;
        int red = (int) ((Math.sin(phase) + 1.0F) * 0.5F * 255.0F);
        int blue = (int) ((Math.sin(phase + 4.1887903F) + 1.0F) * 0.1F * 255.0F);
        RenderManager rm = renderManager != null ? renderManager : RenderManager.instance;
        GL11.glRotatef(180.0F - rm.playerViewY, 0.0F, 1.0F, 0.0F);
        GL11.glRotatef(-rm.playerViewX, 1.0F, 0.0F, 0.0F);
        GL11.glScalef(0.3F, 0.3F, 0.3F);
        Tessellator t = Tessellator.mcc$get$instance();
        t.startDrawingQuads();
        t.setBrightness(0xF000F0);
        t.setColorRGBA_I(red << 16 | 255 << 8 | blue, 128);
        t.setNormal(0.0F, 1.0F, 0.0F);
        t.addVertexWithUV(-0.5D, -0.25D, 0.0D, u0, v1);
        t.addVertexWithUV(0.5D, -0.25D, 0.0D, u1, v1);
        t.addVertexWithUV(0.5D, 0.75D, 0.0D, u1, v0);
        t.addVertexWithUV(-0.5D, 0.75D, 0.0D, u0, v0);
        t.draw();
        GL11.glPopMatrix();
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        return ORBS;
    }
}
