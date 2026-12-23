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
 * Class swap of a legacy coremod (see {@code PlayerSwapRuntime}): the methods of {@code Entity} the player class of a coremod overrides: {@code move}, {@code isShiftKeyDown} (the 1.12 sneaking).
 * Each handler asks first whether the player's legacy class overrides the method ({@code ClassSwaps.ACTIVE} is false in a pack without such a coremod: one boolean
 * read) and then runs the override in place of the game's method; the override's own {@code super} call reaches the game's code again.
 */
@CoremodHook
@Mixin(net.minecraft.world.entity.Entity.class)
public abstract class PlayerSwapEntityMixin {
    @Inject(method = "move", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$swapMove(net.minecraft.world.entity.MoverType type, net.minecraft.world.phys.Vec3 pos, CallbackInfo ci) {
        if (ClassSwaps.ACTIVE && PlayerSwapRuntime.wants(this, SwapSlot.MOVE)
                && PlayerSwapRuntime.call(this, SwapSlot.MOVE, type, pos, null) != PlayerSwapRuntime.NOT_HANDLED) ci.cancel();
    }

    @Inject(method = "isShiftKeyDown", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$swapIsShiftKeyDown(CallbackInfoReturnable<Boolean> cir) {
        if (!ClassSwaps.ACTIVE || !PlayerSwapRuntime.wants(this, SwapSlot.SNEAKING)) return;
        Object result = PlayerSwapRuntime.call(this, SwapSlot.SNEAKING, null, null, null);
        if (result != PlayerSwapRuntime.NOT_HANDLED) cir.setReturnValue((Boolean) result);
    }

    @Inject(method = "isSprinting", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$swapIsSprinting(CallbackInfoReturnable<Boolean> cir) {
        if (!ClassSwaps.ACTIVE || !PlayerSwapRuntime.wants(this, SwapSlot.SPRINTING)) return;
        Object result = PlayerSwapRuntime.call(this, SwapSlot.SPRINTING, null, null, null);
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

    @Inject(method = "getEyeHeight()F", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$swapGetEyeHeight(CallbackInfoReturnable<Float> cir) {
        if (!ClassSwaps.ACTIVE || !PlayerSwapRuntime.wants(this, SwapSlot.EYE_HEIGHT)) return;
        Object result = PlayerSwapRuntime.call(this, SwapSlot.EYE_HEIGHT, null, null, null);
        if (result != PlayerSwapRuntime.NOT_HANDLED) cir.setReturnValue((Float) result);
    }

    @Inject(method = "handleInsidePortal", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$swapSetAsInsidePortal(net.minecraft.core.BlockPos pos, CallbackInfo ci) {
        if (ClassSwaps.ACTIVE && PlayerSwapRuntime.wants(this, SwapSlot.PORTAL)
                && PlayerSwapRuntime.call(this, SwapSlot.PORTAL, null, pos, null) != PlayerSwapRuntime.NOT_HANDLED) ci.cancel();
    }
}
