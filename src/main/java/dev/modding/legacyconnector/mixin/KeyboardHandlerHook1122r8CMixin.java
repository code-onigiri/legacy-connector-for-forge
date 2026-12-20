package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.KeyboardHandler;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.client.CoremodSitesR8C1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site (generic, {@code client.CoremodSitesR8C1122.DISPATCH_KEYS}): 1.12.2 coremods put a hook into {@code Minecraft.dispatchKeypresses}
 * for every key press that is neither the fullscreen nor the screenshot key. 1.21 handles those keys in {@code KeyboardHandler.keyPress}: the hooks
 * run first thing there (with the key as the LWJGL 2 event); when a hook toggled the narrator itself, the game's own narrator key (Ctrl+B) is left
 * out for that press so it toggles once. A no-op without such a hook.
 */
@CoremodHook
@Mixin(KeyboardHandler.class)
public abstract class KeyboardHandlerHook1122r8CMixin {
    /** Also marks the game's own handling of a key for the shim's {@code Minecraft.dispatchKeypresses} (its global keys then ran already). */
    @WrapMethod(method = "keyPress", require = 0)
    private void legacyconnector$coremodR8cKeyPress(long window, int key, int scancode, int action, int modifiers, Operation<Void> original) {
        boolean outer = CoremodSitesR8C1122.keyPressStart(window, key, scancode, action);
        try {
            original.call(window, key, scancode, action, modifiers);
        } finally {
            CoremodSitesR8C1122.keyPressEnd(outer);
        }
    }

    /** The Ctrl check of the narrator key (the second Ctrl check of keyPress; the first is the screenshot key's). */
    @WrapOperation(method = "keyPress", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/gui/screens/Screen;hasControlDown()Z", ordinal = 1), require = 0)
    private boolean legacyconnector$coremodR8cNarratorKey(Operation<Boolean> original) {
        if (CoremodSitesR8C1122.DISPATCH_KEYS.listed() && CoremodSitesR8C1122.narratorTaken()) return false;
        return original.call();
    }
}
