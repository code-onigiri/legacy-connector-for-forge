package dev.modding.legacyconnector.mixin;

import dev.modding.legacyconnector.core.swap.ClassSwaps;
import dev.modding.legacyconnector.core.swap.PlayerSwapRuntime;
import dev.modding.legacyconnector.core.swap.SwapSlot;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Class swap of a legacy coremod (see {@code PlayerSwapRuntime}): {@code LocalPlayer} (client).
 * Each handler asks first whether the player's legacy class overrides the method ({@code ClassSwaps.ACTIVE} is false in a pack without such a coremod: one boolean
 * read) and then runs the override in place of the game's method; the override's own {@code super} call reaches the game's code again.
 */
@CoremodHook
@Mixin(net.minecraft.client.player.LocalPlayer.class)
public abstract class PlayerSwapLocalMixin {
    @Inject(method = "tick", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$swapTick(CallbackInfo ci) {
        if (ClassSwaps.ACTIVE && PlayerSwapRuntime.wants(this, SwapSlot.TICK)
                && PlayerSwapRuntime.call(this, SwapSlot.TICK, null, null, null) != PlayerSwapRuntime.NOT_HANDLED) ci.cancel();
    }

    @Inject(method = "aiStep", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$swapAiStep(CallbackInfo ci) {
        if (ClassSwaps.ACTIVE && PlayerSwapRuntime.wants(this, SwapSlot.LIVING_UPDATE)
                && PlayerSwapRuntime.call(this, SwapSlot.LIVING_UPDATE, null, null, null) != PlayerSwapRuntime.NOT_HANDLED) ci.cancel();
    }

    @Inject(method = "serverAiStep", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$swapServerAiStep(CallbackInfo ci) {
        if (ClassSwaps.ACTIVE && PlayerSwapRuntime.wants(this, SwapSlot.ACTION_STATE)
                && PlayerSwapRuntime.call(this, SwapSlot.ACTION_STATE, null, null, null) != PlayerSwapRuntime.NOT_HANDLED) ci.cancel();
    }

    @Inject(method = "rideTick", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$swapRideTick(CallbackInfo ci) {
        if (ClassSwaps.ACTIVE && PlayerSwapRuntime.wants(this, SwapSlot.RIDE)
                && PlayerSwapRuntime.call(this, SwapSlot.RIDE, null, null, null) != PlayerSwapRuntime.NOT_HANDLED) ci.cancel();
    }

    @Inject(method = "move", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$swapMove(net.minecraft.world.entity.MoverType type, net.minecraft.world.phys.Vec3 pos, CallbackInfo ci) {
        if (ClassSwaps.ACTIVE && PlayerSwapRuntime.wants(this, SwapSlot.MOVE)
                && PlayerSwapRuntime.call(this, SwapSlot.MOVE, type, pos, null) != PlayerSwapRuntime.NOT_HANDLED) ci.cancel();
    }

    @Inject(method = "moveTowardsClosestSpace(DD)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$swapPushOut(double x, double z, CallbackInfo ci) {
        if (ClassSwaps.ACTIVE && PlayerSwapRuntime.wants(this, SwapSlot.PUSH_OUT)
                && PlayerSwapRuntime.call(this, SwapSlot.PUSH_OUT, x, z, null) != PlayerSwapRuntime.NOT_HANDLED) ci.cancel();
    }

    @Inject(method = "hurt", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$swapHurt(net.minecraft.world.damagesource.DamageSource source, float amount, CallbackInfoReturnable<Boolean> cir) {
        if (!ClassSwaps.ACTIVE || !PlayerSwapRuntime.wants(this, SwapSlot.HURT)) return;
        Object result = PlayerSwapRuntime.call(this, SwapSlot.HURT, source, amount, null);
        if (result != PlayerSwapRuntime.NOT_HANDLED) cir.setReturnValue((Boolean) result);
    }

    @Inject(method = "isShiftKeyDown", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$swapIsShiftKeyDown(CallbackInfoReturnable<Boolean> cir) {
        if (!ClassSwaps.ACTIVE || !PlayerSwapRuntime.wants(this, SwapSlot.SNEAKING)) return;
        Object result = PlayerSwapRuntime.call(this, SwapSlot.SNEAKING, null, null, null);
        if (result != PlayerSwapRuntime.NOT_HANDLED) cir.setReturnValue((Boolean) result);
    }

    @Inject(method = "startRiding(Lnet/minecraft/world/entity/Entity;Z)Z", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$swapStartRiding(net.minecraft.world.entity.Entity vehicle, boolean force, CallbackInfoReturnable<Boolean> cir) {
        if (!ClassSwaps.ACTIVE || !PlayerSwapRuntime.wants(this, SwapSlot.MOUNT)) return;
        Object result = PlayerSwapRuntime.call(this, SwapSlot.MOUNT, vehicle, force, null);
        if (result != PlayerSwapRuntime.NOT_HANDLED) cir.setReturnValue((Boolean) result);
    }

    @Inject(method = "isEffectiveAi", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$swapIsEffectiveAi(CallbackInfoReturnable<Boolean> cir) {
        if (!ClassSwaps.ACTIVE || !PlayerSwapRuntime.wants(this, SwapSlot.SERVER_WORLD)) return;
        Object result = PlayerSwapRuntime.call(this, SwapSlot.SERVER_WORLD, null, null, null);
        if (result != PlayerSwapRuntime.NOT_HANDLED) cir.setReturnValue((Boolean) result);
    }
}
