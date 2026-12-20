package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.monster.EnderMan;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site (generic, {@code CoremodSitesWorld.ENDER_DODGE}): 1.7.10 coremods decided whether {@code EntityEnderman.attackEntityFrom}
 * dodges a hit by teleporting (weapons that pin endermen in place, or make them dodge more). The answer replaces the projectile check of
 * {@code EnderMan.hurt}; a no-op without such a hook.
 */
@CoremodHook
@Mixin(EnderMan.class)
public abstract class EnderManDodgeHookMixin {
    @WrapOperation(method = "hurt", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/damagesource/DamageSource;is(Lnet/minecraft/tags/TagKey;)Z"), require = 0)
    private boolean legacyconnector$coremodDodge(DamageSource source, TagKey<DamageType> tag, Operation<Boolean> original, @Local(argsOnly = true) float amount) {
        boolean projectile = original.call(source, tag);
        if (!CoremodSitesWorld.ENDER_DODGE.listed()) return projectile;
        Boolean dodge = CoremodSitesWorld.enderDodges((EnderMan) (Object) this, source, amount);
        return dodge != null ? dodge : projectile;
    }
}
