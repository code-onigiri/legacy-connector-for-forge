package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Monster;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSites;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site (generic, {@code CoremodSites.MOB_ATTACK}): 1.7.10 coremods replaced the {@code target.attackEntityFrom(source, amount)} of
 * {@code EntityMob.attackEntityAsMob} (a hostile mob's melee hit) with a hook of their own (blocking, damage resistance), which damages the target
 * itself. Only hostile mobs ({@link Monster}, 1.7.10's EntityMob) went through that method. A no-op without such a hook.
 */
@CoremodHook
@Mixin(Mob.class)
public abstract class MobAttackHookMixin {
    @WrapOperation(method = "doHurtTarget", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/entity/Entity;hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z"), require = 0)
    private boolean legacyconnector$coremodMobAttack(Entity target, DamageSource source, float amount, Operation<Boolean> original) {
        if ((Object) this instanceof Monster && CoremodSites.MOB_ATTACK.listed()) {
            Boolean result = CoremodSites.mobAttack((Mob) (Object) this, target, source, amount);
            if (result != null) return result;
        }
        return original.call(target, source, amount);
    }
}
