package legacyconnector.v1_7_10.net.minecraft.client.renderer.entity;

import legacyconnector.v1_7_10.net.minecraft.client.model.ModelSkeletonHead;
import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.entity.projectile.EntityWitherSkull;
import legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation;
import legacyconnector.v1_7_10.org.lwjgl.opengl.GL11;

/** 1.7.10's wither skull renderer (also the base of mod skull projectiles): a skull head turned the way it flies. */
public class RenderWitherSkull extends Render {
    private static final ResourceLocation INVULNERABLE = new ResourceLocation("textures/entity/wither/wither_invulnerable.png");
    private static final ResourceLocation WITHER = new ResourceLocation("textures/entity/wither/wither.png");
    private final ModelSkeletonHead skeletonHeadModel = new ModelSkeletonHead();

    @Override
    public void doRender(Entity entity, double x, double y, double z, float yaw, float partialTicks) {
        GL11.glPushMatrix();
        GL11.glDisable(GL11.GL_CULL_FACE);
        float rotYaw = lerpAngle(Entity.mcc$get$prevRotationYaw(entity), Entity.mcc$get$rotationYaw(entity), partialTicks);
        float prevPitch = Entity.mcc$get$prevRotationPitch(entity);
        float pitch = prevPitch + (Entity.mcc$get$rotationPitch(entity) - prevPitch) * partialTicks;
        GL11.glTranslatef((float) x, (float) y, (float) z);
        GL11.glScalef(-1.0F, -1.0F, 1.0F);
        GL11.glEnable(GL11.GL_ALPHA_TEST);
        bindEntityTexture(entity);
        skeletonHeadModel.render(entity, 0.0F, 0.0F, 0.0F, rotYaw, pitch, 0.0625F);
        GL11.glPopMatrix();
    }

    private static float lerpAngle(float from, float to, float partialTicks) {
        float d = to - from;
        while (d < -180.0F) d += 360.0F;
        while (d >= 180.0F) d -= 360.0F;
        return from + partialTicks * d;
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        return entity instanceof EntityWitherSkull skull && skull.isInvulnerable() ? INVULNERABLE : WITHER;
    }
}
