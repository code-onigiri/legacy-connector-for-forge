package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.player.KeyboardInput;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesModern1122b;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook sites (generic, {@code CoremodSitesModern1122b.Client.STRAFE_LEFT/STRAFE_RIGHT}): 1.12.2 coremods answer the step the strafe moves by
 * for the left and the right key ({@code MovementInputFromOptions.updatePlayerMoveState}, 1.21's {@code KeyboardInput.tick}, the second impulse). A
 * no-op without such a hook.
 */
@CoremodHook
@Mixin(KeyboardInput.class)
public abstract class KeyboardInputHookModern1122bMixin {
    @WrapOperation(method = "tick", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/KeyboardInput;calculateImpulse(ZZ)F", ordinal = 1), require = 0)
    private float legacyconnector$coremodModernStrafe(boolean left, boolean right, Operation<Float> original) {
        float value = original.call(left, right);
        return CoremodSitesModern1122b.Client.STRAFE_LEFT.listed() || CoremodSitesModern1122b.Client.STRAFE_RIGHT.listed()
                ? CoremodSitesModern1122b.Client.strafe(left, right, value) : value;
    }
}
