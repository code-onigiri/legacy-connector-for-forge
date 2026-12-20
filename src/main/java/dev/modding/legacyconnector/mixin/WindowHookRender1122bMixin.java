package dev.modding.legacyconnector.mixin;

import com.mojang.blaze3d.platform.Window;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.client.CoremodSitesRender1122b;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Coremod hook site (generic, {@code CoremodSitesRender1122b.GUI_SCALE_UNICODE}): 1.12.2 coremods hooked {@code ScaledResolution}, whose unicode flag forces
 * an even GUI scale. 1.21 applies the same rule in {@code Window.calculateScale} (the legacy shim's ScaledResolution reads the window's scale). A no-op
 * without such a hook.
 */
@CoremodHook
@Mixin(Window.class)
public abstract class WindowHookRender1122bMixin {
    @ModifyVariable(method = "calculateScale", at = @At("HEAD"), argsOnly = true, require = 0)
    private boolean legacyconnector$coremodGuiScaleUnicode(boolean forceUnicode) {
        return CoremodSitesRender1122b.GUI_SCALE_UNICODE.listed() ? CoremodSitesRender1122b.passBoolean(CoremodSitesRender1122b.GUI_SCALE_UNICODE, forceUnicode)
                : forceUnicode;
    }
}
