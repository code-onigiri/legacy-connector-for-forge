package legacyconnector.v1_12_2.compat.botania;

import legacyconnector.v1_12_2.net.minecraft.client.model.ModelBiped;
import legacyconnector.v1_12_2.net.minecraft.client.model.ModelRenderer;
import legacyconnector.v1_12_2.net.minecraft.entity.Entity;
import legacyconnector.v1_12_2.net.minecraft.entity.item.EntityArmorStand;
import legacyconnector.v1_12_2.net.minecraft.inventory.EntityEquipmentSlot;

/** 1.12.2's base of armor models: poses like the wearer, and like an armor stand on one. */
public class ModelArmor extends ModelBiped {
    protected final EntityEquipmentSlot slot;

    public ModelArmor(EntityEquipmentSlot slot) {
        this.slot = slot;
    }

    @Override
    public void setRotationAngles(float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, float scale, Entity entity) {
        if (!(entity instanceof EntityArmorStand)) {
            super.setRotationAngles(limbSwing, limbSwingAmount, ageInTicks, netHeadYaw, headPitch, scale, entity);
            return;
        }
        // an armor stand stands still: the armor hangs straight
        for (ModelRenderer part : new ModelRenderer[] {bipedHead, bipedBody, bipedLeftArm, bipedRightArm, bipedLeftLeg, bipedRightLeg}) setRotateAngle(part, 0F, 0F, 0F);
        bipedHeadwear.rotateAngleX = bipedHeadwear.rotateAngleY = bipedHeadwear.rotateAngleZ = 0F;
    }

    protected void setRotateAngle(ModelRenderer part, float x, float y, float z) {
        part.rotateAngleX = x;
        part.rotateAngleY = y;
        part.rotateAngleZ = z;
    }
}
