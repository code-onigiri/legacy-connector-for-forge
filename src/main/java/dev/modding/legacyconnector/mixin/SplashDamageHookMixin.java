package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site (generic, {@code CoremodSitesWorld.SPLASH_DAMAGE}): 1.7.10 coremods dealt the damage of instant harm (and instant health on undead)
 * themselves. A no-op without such hooks.
 */
@CoremodHook
@Mixin(targets = "net.minecraft.world.effect.HealOrHarmMobEffect")
public abstract class SplashDamageHookMixin {
    @WrapOperation(method = "applyInstantenousEffect", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"), require = 0)
    private boolean legacyconnector$coremodSplash(LivingEntity target, DamageSource source, float amount, Operation<Boolean> original, Entity direct,
            Entity indirect, LivingEntity living, int amplifier, double strength) {
        if (CoremodSitesWorld.SPLASH_DAMAGE.listed() && CoremodSitesWorld.splashDamage((MobEffect) (Object) this, indirect, target, amplifier, strength)) return true;
        return original.call(target, source, amount);
    }
}
