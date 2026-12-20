package dev.modding.legacyconnector.mixin;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.client.CoremodSitesRender1122b;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Coremod hook site (generic, {@code CoremodSitesRender1122b.COLOR_ALPHA}): 1.12.2 coremods hooked {@code GlStateManager.color}, the colour every draw was
 * tinted with, and answer its alpha. 1.21's equivalent is the shader colour. The legacy shim's GlStateManager.color has its own site (its colour is the
 * emulated vertex colour, which does not come here). A no-op without such a hook.
 */
@CoremodHook
@Mixin(RenderSystem.class)
public abstract class RenderSystemHookRender1122bMixin {
    @ModifyVariable(method = "setShaderColor", at = @At("HEAD"), argsOnly = true, ordinal = 3, require = 0)
    private static float legacyconnector$coremodShaderColorAlpha(float alpha) {
        return CoremodSitesRender1122b.COLOR_ALPHA.listed() ? CoremodSitesRender1122b.colorAlpha(alpha) : alpha;
    }
}
