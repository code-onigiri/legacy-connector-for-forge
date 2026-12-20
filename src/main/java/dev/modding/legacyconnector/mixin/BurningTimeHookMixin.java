package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site (generic, {@code CoremodSitesWorld.FIRE_PROTECTION}): 1.7.10 coremods changed the fire protection level that shortens burning (1.21: the
 * burning time attribute, scaled by the hooked level). A no-op without such hooks.
 */
@CoremodHook
@Mixin(LivingEntity.class)
public abstract class BurningTimeHookMixin {
    @WrapOperation(method = "igniteForTicks", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;getAttributeValue(Lnet/minecraft/core/Holder;)D"), require = 0)
    private double legacyconnector$coremodBurning(LivingEntity self, Holder<Attribute> attribute, Operation<Double> original) {
        double factor = original.call(self, attribute);
        return CoremodSitesWorld.FIRE_PROTECTION.listed() ? CoremodSitesWorld.burningFactor(self, factor) : factor;
    }
}
