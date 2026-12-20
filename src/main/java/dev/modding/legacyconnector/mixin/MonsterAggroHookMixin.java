package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site (generic, {@code CoremodSitesWorld.AGGRO}): 1.7.10 coremods decided whether a hurt monster turns on its attacker (1.21: the
 * attacker is not recorded, so revenge goals do not pick it). Monsters only; a no-op without such hooks.
 */
@CoremodHook
@Mixin(LivingEntity.class)
public abstract class MonsterAggroHookMixin {
    @WrapOperation(method = "hurt", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/LivingEntity;setLastHurtByMob(Lnet/minecraft/world/entity/LivingEntity;)V"), require = 0)
    private void legacyconnector$coremodAggro(LivingEntity self, LivingEntity attacker, Operation<Void> original, DamageSource source, float amount) {
        if (attacker != null && CoremodSitesWorld.AGGRO.listed() && !CoremodSitesWorld.aggro(self, source, amount)) return;
        original.call(self, attacker);
    }
}
