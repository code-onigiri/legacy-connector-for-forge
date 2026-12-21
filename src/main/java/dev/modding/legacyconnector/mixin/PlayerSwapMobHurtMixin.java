package dev.modding.legacyconnector.mixin;

import dev.modding.legacyconnector.core.swap.ClassSwaps;
import dev.modding.legacyconnector.core.swap.PlayerSwapRuntime;
import dev.modding.legacyconnector.core.swap.SwapSlot;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Class swap of a legacy coremod for mobs (see {@code PlayerSwapRuntime}, only with a swap that names a class other than a player's): {@code hurt}.
 * A modern mob class that overrides {@code hurt} runs its own remainder after {@code super.hurt}; the override of the legacy subclass is therefore
 * dispatched at the head of each such class (the outermost call), not at {@code LivingEntity.hurt} alone, where the forwarded call would run that
 * remainder a second time. Nested calls of the same entity inside the dispatch run natively ({@code SwapGuard}).
 */
@CoremodHook
@Mixin({
        net.minecraft.world.entity.LivingEntity.class,
        net.minecraft.world.entity.animal.horse.AbstractHorse.class,
        net.minecraft.world.entity.ambient.Bat.class,
        net.minecraft.world.entity.monster.Zombie.class,
        net.minecraft.world.entity.monster.EnderMan.class,
        net.minecraft.world.entity.monster.Ghast.class,
        net.minecraft.world.entity.animal.Squid.class,
        net.minecraft.world.entity.animal.IronGolem.class,
        net.minecraft.world.entity.monster.Silverfish.class,
        net.minecraft.world.entity.boss.wither.WitherBoss.class,
        net.minecraft.world.entity.animal.Wolf.class,
        net.minecraft.world.entity.animal.Parrot.class,
        net.minecraft.world.entity.monster.Guardian.class,
        net.minecraft.world.entity.monster.Shulker.class
    })
public abstract class PlayerSwapMobHurtMixin {
    @Inject(method = "hurt(Lnet/minecraft/world/damagesource/DamageSource;F)Z", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$swapMobHurt(net.minecraft.world.damagesource.DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (!ClassSwaps.NON_PLAYER || !PlayerSwapRuntime.wants(this, SwapSlot.HURT)) return;
        Object result = PlayerSwapRuntime.call(this, SwapSlot.HURT, source, amount, null);
        if (result != PlayerSwapRuntime.NOT_HANDLED) cir.setReturnValue((Boolean) result);
    }
}
