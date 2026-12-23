package legacyconnector.v1_12_2.net.minecraft.client.model;

import legacyconnector.v1_12_2.net.minecraft.entity.Entity;

/** The player and zombie head: the plain head of a 64x64 skin with the skin's hat layer around it. */
public class ModelHumanoidHead extends ModelSkeletonHead {
    private final ModelRenderer head;

    public ModelHumanoidHead() {
        super(0, 0, 64, 64);
        head = new ModelRenderer(this, 32, 0);
        head.addBox(-4.0F, -8.0F, -4.0F, 8, 8, 8, 0.25F);
    }

    @Override
    public void render(Entity entity, float limbSwing, float limbSwingAmount, float age, float yaw, float pitch, float scale) {
        super.render(entity, limbSwing, limbSwingAmount, age, yaw, pitch, scale);
        head.render(scale);
    }

    @Override
    public void setRotationAngles(float limbSwing, float limbSwingAmount, float age, float yaw, float pitch, float scale, Entity entity) {
        super.setRotationAngles(limbSwing, limbSwingAmount, age, yaw, pitch, scale, entity);
        copyModelAngles(skeletonHead, head);
    }
}
