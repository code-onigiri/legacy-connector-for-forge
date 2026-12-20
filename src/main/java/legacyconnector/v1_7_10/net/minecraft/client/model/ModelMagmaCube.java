package legacyconnector.v1_7_10.net.minecraft.client.model;

import legacyconnector.v1_7_10.net.minecraft.entity.Entity;
import legacyconnector.v1_7_10.net.minecraft.entity.EntityLivingBase;
import legacyconnector.v1_7_10.net.minecraft.entity.monster.EntitySlime;

/** 1.7.10's magma cube: eight one-pixel slices around a core, spreading apart while it jumps. */
public class ModelMagmaCube extends ModelBase {
    public ModelRenderer[] segments = new ModelRenderer[8];
    public ModelRenderer core;

    public ModelMagmaCube() {
        for (int i = 0; i < segments.length; ++i) {
            int u = 0;
            int v = i;
            if (i == 2) {
                u = 24;
                v = 10;
            } else if (i == 3) {
                u = 24;
                v = 19;
            }
            segments[i] = new ModelRenderer(this, u, v);
            segments[i].addBox(-4.0F, 16 + i, -4.0F, 8, 1, 8);
        }
        core = new ModelRenderer(this, 0, 16);
        core.addBox(-2.0F, 18.0F, -2.0F, 4, 4, 4);
    }

    /** The squish of a slime at this frame (the modern slime's when it is one). */
    public static float squish(EntitySlime slime, float partialTicks) {
        if (slime.mcc$entity instanceof net.minecraft.world.entity.monster.Slime modern) {
            return net.minecraft.util.Mth.lerp(partialTicks, modern.oSquish, modern.squish);
        }
        return slime.prevSquishFactor + (slime.squishFactor - slime.prevSquishFactor) * partialTicks;
    }

    @Override
    public void setLivingAnimations(EntityLivingBase entity, float a, float b, float partialTicks) {
        float f = entity instanceof EntitySlime slime ? Math.max(0.0F, squish(slime, partialTicks)) : 0.0F;
        for (int i = 0; i < segments.length; ++i) segments[i].rotationPointY = -(4 - i) * f * 1.7F;
    }

    @Override
    public void render(Entity entity, float limbSwing, float limbSwingAmount, float age, float headYaw, float headPitch, float scale) {
        setRotationAngles(limbSwing, limbSwingAmount, age, headYaw, headPitch, scale, entity);
        core.render(scale);
        for (ModelRenderer segment : segments) segment.render(scale);
    }
}
