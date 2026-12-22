package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesMore1122;
import dev.modding.legacyconnector.v1_12_2.entity.AttributeView1122;
import legacyconnector.v1_12_2.net.minecraft.entity.ai.attributes.AbstractAttributeMap;
import legacyconnector.v1_12_2.net.minecraft.entity.ai.attributes.IAttribute;
import org.spongepowered.asm.mixin.Shadow;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

@CoremodHook
@Mixin(AttributeInstance.class)
public abstract class AttributeInstanceHook1122Mixin implements AttributeView1122.Holder {
    @Shadow private boolean dirty;
    @Unique private AttributeView1122 legacyconnector$attribute1122;

    @Override
    public AttributeView1122 legacyconnector$attribute1122(AbstractAttributeMap map, IAttribute attribute) {
        if (legacyconnector$attribute1122 == null || legacyconnector$attribute1122.getAttribute() != attribute) {
            legacyconnector$attribute1122 = new AttributeView1122(map, attribute, (AttributeInstance) (Object) this);
            // A native entity may have cached its value before the legacy map was bound.
            dirty = true;
        }
        return legacyconnector$attribute1122;
    }

    @ModifyReturnValue(method = "calculateValue", at = @At("RETURN"))
    private double legacyconnector$attributeValue(double value) {
        return legacyconnector$attribute1122 == null ? value : CoremodSitesMore1122.attributeValue(value, legacyconnector$attribute1122);
    }
}
