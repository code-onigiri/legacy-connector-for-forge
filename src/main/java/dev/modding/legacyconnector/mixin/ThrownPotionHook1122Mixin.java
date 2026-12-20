package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrownPotion;
import org.spongepowered.asm.mixin.injection.At;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesMore1122;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Coremod hook sites (generic, {@code CoremodSitesMore1122.SPLASH_INSTANT}, {@code SPLASH_EFFECT}): 1.12.2 coremods leave a splash potion's instant effect or lasting effect off an entity when a hook answers true. A no-op without such a hook.
 */
@CoremodHook
@Mixin(ThrownPotion.class)
public abstract class ThrownPotionHook1122Mixin {
    @WrapOperation(method = "applySplash", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/effect/MobEffect;applyInstantenousEffect(Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/Entity;Lnet/minecraft/world/entity/LivingEntity;ID)V"),
            require = 0)
    private void legacyconnector$coremodSplashInstant(MobEffect effect, Entity source, Entity indirect, LivingEntity target, int amplifier, double health,
            Operation<Void> original, @Local(ordinal = 0) MobEffectInstance instance) {
        if (CoremodSitesMore1122.SPLASH_INSTANT.listed() && CoremodSitesMore1122.splashCancelled(CoremodSitesMore1122.SPLASH_INSTANT, (ThrownPotion) (Object) this, target, instance)) return;
        original.call(effect, source, indirect, target, amplifier, health);
    }

    @WrapOperation(method = "applySplash", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;addEffect(Lnet/minecraft/world/effect/MobEffectInstance;Lnet/minecraft/world/entity/Entity;)Z"), require = 0)
    private boolean legacyconnector$coremodSplashEffect(LivingEntity target, MobEffectInstance instance, Entity source, Operation<Boolean> original) {
        if (CoremodSitesMore1122.SPLASH_EFFECT.listed() && CoremodSitesMore1122.splashCancelled(CoremodSitesMore1122.SPLASH_EFFECT, (ThrownPotion) (Object) this, target, instance)) return false;
        return original.call(target, instance, source);
    }
}
