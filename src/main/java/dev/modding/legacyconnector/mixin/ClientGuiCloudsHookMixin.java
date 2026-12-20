package dev.modding.legacyconnector.mixin;

import net.minecraft.client.CloudStatus;
import net.minecraft.client.Options;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesClientGui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Coremod hook site of 1.7.10's {@code GameSettings.shouldRenderClouds} (generic, {@link CoremodSitesClientGui#CLOUDS}): {@code Options.getCloudsType}
 * is the same rule (render distance at least 4 and clouds on); a hook answers whether clouds render. No-op without such hooks.
 */
@CoremodHook
@Mixin(Options.class)
public abstract class ClientGuiCloudsHookMixin {
    @Inject(method = "getCloudsType()Lnet/minecraft/client/CloudStatus;", at = @At("RETURN"), cancellable = true, require = 0)
    private void legacyconnector$coremodClouds(CallbackInfoReturnable<CloudStatus> cir) {
        if (!CoremodSitesClientGui.CLOUDS.listed()) return;
        CloudStatus modern = cir.getReturnValue();
        CloudStatus chosen = CoremodSitesClientGui.clouds((Options) (Object) this, modern);
        if (chosen != modern) cir.setReturnValue(chosen);
    }
}
