package dev.modding.legacyconnector.mixin;

import net.minecraft.client.Options;
import net.minecraft.nbt.CompoundTag;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesModern1122b;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Coremod hook site (generic, {@code CoremodSitesModern1122b.Client.OPTIONS_FIX}): 1.12.2 coremods fix the options file's tag before the game's data
 * fixers run ({@code GameSettings.dataFix}, 1.21's {@code Options.dataFix}, first thing). The first load runs before mods are constructed, so hooks
 * apply to later loads. A no-op without such a hook.
 */
@CoremodHook
@Mixin(Options.class)
public abstract class OptionsDataFixHookModern1122bMixin {
    @Inject(method = "dataFix", at = @At("HEAD"), require = 0)
    private void legacyconnector$coremodModernOptionsFix(CompoundTag tag, CallbackInfoReturnable<CompoundTag> cir) {
        if (CoremodSitesModern1122b.Client.OPTIONS_FIX.listed()) CoremodSitesModern1122b.Client.optionsFix(tag);
    }
}
