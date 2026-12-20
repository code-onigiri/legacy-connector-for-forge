package dev.modding.legacyconnector.mixin;

import net.minecraft.client.Options;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook sites of the options file (generic, {@link CoremodSitesClient#OPTIONS_LOADED}, {@link CoremodSitesClient#OPTIONS_SAVING}): 1.7.10's
 * {@code GameSettings.loadOptions} after the key bindings were re-hashed, and {@code saveOptions} before the lines are written. No-ops without such hooks.
 */
@CoremodHook
@Mixin(Options.class)
public abstract class ClientOptionsHookMixin {
    @Inject(method = "load(Z)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/KeyMapping;resetMapping()V", shift = At.Shift.AFTER), require = 0)
    private void legacyconnector$coremodOptionsLoaded(boolean limited, CallbackInfo ci) {
        if (CoremodSitesClient.OPTIONS_LOADED.listed()) CoremodSitesClient.options(CoremodSitesClient.OPTIONS_LOADED);
    }

    @Inject(method = "save()V", at = @At("HEAD"), require = 0)
    private void legacyconnector$coremodOptionsSaving(CallbackInfo ci) {
        if (CoremodSitesClient.OPTIONS_SAVING.listed()) CoremodSitesClient.options(CoremodSitesClient.OPTIONS_SAVING);
    }
}
