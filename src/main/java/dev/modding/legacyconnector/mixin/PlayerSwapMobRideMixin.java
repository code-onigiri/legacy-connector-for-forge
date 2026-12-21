package dev.modding.legacyconnector.mixin;

import dev.modding.legacyconnector.core.swap.ClassSwaps;
import dev.modding.legacyconnector.core.swap.PlayerSwapRuntime;
import dev.modding.legacyconnector.core.swap.SwapSlot;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Class swap of a legacy coremod for mobs (only with a swap that names a class other than a player's): {@code rideTick} ({@code updateRidden}), at the
 * head of each class that overrides it so that the forwarded call does not run a subclass remainder twice (see {@code PlayerSwapMobHurtMixin}).
 */
@CoremodHook
@Mixin({
        net.minecraft.world.entity.Entity.class,
        net.minecraft.world.entity.LivingEntity.class,
        net.minecraft.world.entity.monster.AbstractSkeleton.class
    })
public abstract class PlayerSwapMobRideMixin {
    @Inject(method = "rideTick", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$swapMobRideTick(CallbackInfo ci) {
        if (ClassSwaps.NON_PLAYER && PlayerSwapRuntime.wants(this, SwapSlot.RIDE)
                && PlayerSwapRuntime.call(this, SwapSlot.RIDE, null, null, null) != PlayerSwapRuntime.NOT_HANDLED) ci.cancel();
    }
}
