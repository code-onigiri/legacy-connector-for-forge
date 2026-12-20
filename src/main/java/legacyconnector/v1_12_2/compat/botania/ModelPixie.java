package legacyconnector.v1_12_2.compat.botania;

import legacyconnector.v1_12_2.net.minecraft.client.model.ModelBase;
import legacyconnector.v1_12_2.net.minecraft.client.model.ModelRenderer;
import legacyconnector.v1_12_2.net.minecraft.entity.Entity;
import legacyconnector.v1_12_2.net.minecraft.util.math.MathHelper;

/** A pixie: a small cube with four flapping wings, laid out for 1.12.2's 32x32 pixie textures (1.7.10's had one wing a side). */
public class ModelPixie extends ModelBase {
    private static final float TILT = (float) Math.PI / 12F;

    public ModelRenderer body;
    public ModelRenderer leftWingT;
    public ModelRenderer leftWingB;
    public ModelRenderer rightWingT;
    public ModelRenderer rightWingB;

    public ModelPixie() {
        textureWidth = 32;
        textureHeight = 32;
        body = new ModelRenderer(this, 0, 0);
        body.setRotationPoint(0F, 16F, 0F);
        body.addBox(-2.5F, 0F, -2.5F, 5, 5, 5, 0F);
        leftWingT = wing(2.5F, true, 1F);
        leftWingB = wing(2.5F, false, 1F);
        rightWingT = wing(-2.5F, true, -1F);
        rightWingB = wing(-2.5F, false, -1F);
    }

    private ModelRenderer wing(float x, boolean top, float side) {
        ModelRenderer wing = new ModelRenderer(this, 0, top ? 4 : 11);
        wing.setRotationPoint(x, 18F, 0.5F);
        if (top) wing.addBox(0F, -5F, 0F, 0, 5, 6, 0F);
        else wing.addBox(0F, 0F, 0F, 0, 3, 4, 0F);
        setRotateAngle(wing, top ? TILT : -TILT, side * TILT * (top ? 2F : 1F), side * (top ? TILT : -TILT));
        return wing;
    }

    @Override
    public void render(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, float scale) {
        setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, entity);
        for (ModelRenderer part : new ModelRenderer[] {body, leftWingT, leftWingB, rightWingT, rightWingB}) part.render(scale);
    }

    public void setRotateAngle(ModelRenderer part, float x, float y, float z) {
        part.rotateAngleX = x;
        part.rotateAngleY = y;
        part.rotateAngleZ = z;
    }

    @Override
    public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, float scale, Entity entity) {
        float flap = MathHelper.cos(ageInTicks * 1.7F) * (float) Math.PI;
        leftWingT.rotateAngleY = flap * 0.5F;
        rightWingT.rotateAngleY = -leftWingT.rotateAngleY;
        leftWingB.rotateAngleY = flap * 0.25F;
        rightWingB.rotateAngleY = -leftWingB.rotateAngleY;
    }
}
