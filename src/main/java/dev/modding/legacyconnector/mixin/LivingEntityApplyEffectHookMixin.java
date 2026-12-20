package dev.modding.legacyconnector.mixin;

import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Coremod hook site (generic, {@code CoremodSitesWorld.APPLY_EFFECT}): 1.7.10 coremods could change the effect {@code EntityLivingBase.addPotionEffect}
 * applies (DragonAPI's apply-potion event: resistances, longer or shorter effects). A no-op without such a hook.
 */
@CoremodHook
@Mixin(LivingEntity.class)
public abstract class LivingEntityApplyEffectHookMixin {
    @ModifyVariable(method = "addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z", at = @At("HEAD"), argsOnly = true,
            require = 0)
    private MobEffectInstance legacyconnector$coremodApplyEffect(MobEffectInstance effect) {
        return CoremodSitesWorld.APPLY_EFFECT.listed() ? CoremodSitesWorld.applyingEffect((LivingEntity) (Object) this, effect) : effect;
    }
}
