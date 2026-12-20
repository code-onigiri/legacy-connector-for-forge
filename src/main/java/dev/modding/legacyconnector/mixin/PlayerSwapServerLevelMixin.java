package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import dev.modding.legacyconnector.core.swap.ClassSwaps;
import dev.modding.legacyconnector.core.swap.PlayerSwapRuntime;
import dev.modding.legacyconnector.core.swap.SwapSlot;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Class swap of a legacy coremod for entities other than players (see {@code PlayerSwapRuntime}): the tick of a swapped entity ({@code ServerLevel.tickNonPassenger} calls {@code Entity.tick}). The call site is the one place every class of the
 * entity chain passes through, so a subclass that overrides {@code tick} and calls {@code super} runs its own code once. Only looked at when a swap names a
 * class other than a player's ({@code ClassSwaps.NON_PLAYER}).
 */
@CoremodHook
@Mixin(net.minecraft.server.level.ServerLevel.class)
public abstract class PlayerSwapServerLevelMixin {
    @WrapOperation(method = "tickNonPassenger", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/entity/Entity;tick()V"), require = 0)
    private void legacyconnector$swapEntityTick(net.minecraft.world.entity.Entity entity, Operation<Void> original) {
        if (ClassSwaps.NON_PLAYER && PlayerSwapRuntime.wants(entity, SwapSlot.TICK)
                && PlayerSwapRuntime.call(entity, SwapSlot.TICK, null, null, null) != PlayerSwapRuntime.NOT_HANDLED) return;
        original.call(entity);
    }
}
