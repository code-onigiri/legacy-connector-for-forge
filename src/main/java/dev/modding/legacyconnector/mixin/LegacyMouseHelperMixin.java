package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.player.LocalPlayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Suppresses vanilla {@code LocalPlayer.turn(double, double)} when a legacy mod is actively consuming raw mouse
 * deltas via {@link legacyconnector.v1_7_10.net.minecraft.util.MouseHelper#mouseXYChange()}. Running at the
 * {@code LocalPlayer.turn} call site lets {@link MouseHandler#turnPlayer} still drain {@code accumulatedDX/DY}
 * so the camera does not snap when the mod stops polling.
 */
@Mixin(MouseHandler.class)
public abstract class LegacyMouseHelperMixin {
    @WrapOperation(method = "turnPlayer", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;turn(DD)V"))
    private void legacyconnector$suppressTurnWhenMouseHelperConsumed(LocalPlayer player, double yaw, double pitch, Operation<Void> original) {
        if (legacyconnector.v1_7_10.net.minecraft.util.MouseHelper.mcc$isConsumed()) {
            original.call(player, 0.0D, 0.0D);
        } else {
            original.call(player, yaw, pitch);
        }
    }
}
