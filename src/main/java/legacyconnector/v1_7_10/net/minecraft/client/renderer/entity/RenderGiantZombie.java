package legacyconnector.v1_7_10.net.minecraft.client.renderer.entity;

import legacyconnector.v1_7_10.net.minecraft.client.model.ModelBase;
import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase;
import legacyconnector.v1_7_10.net.minecraft.util.ResourceLocation;
import legacyconnector.v1_7_10.org.lwjgl.opengl.GL11;

/** 1.7.10's giant renderer: a zombie model scaled up ({@code field_77073_a}, 6 for the giant). */
public class RenderGiantZombie extends RenderLiving {
    private static final ResourceLocation ZOMBIE = new ResourceLocation("textures/entity/zombie/zombie.png");
    private final float field_77073_a;

    public RenderGiantZombie(ModelBase model, float shadowSize, float scale) {
        super(model, shadowSize * scale);
        this.field_77073_a = scale;
    }

    @Override
    protected void preRenderCallback(EntityLivingBase entity, float partialTicks) {
        GL11.glScalef(field_77073_a, field_77073_a, field_77073_a);
    }

    @Override
    protected ResourceLocation getEntityTexture(Entity entity) {
        return ZOMBIE;
    }
}
