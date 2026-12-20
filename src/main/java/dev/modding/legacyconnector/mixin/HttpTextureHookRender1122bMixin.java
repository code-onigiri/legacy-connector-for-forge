package dev.modding.legacyconnector.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.HttpTexture;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.client.CoremodSitesRender1122b;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Coremod hook sites (generic, {@code CoremodSitesRender1122b.SKIN_READ}, {@code SKIN_OPAQUE}): 1.12.2 coremods hooked {@code ImageBufferDownload}, which
 * turned every downloaded skin into the 64x64 layout and made its hidden parts opaque. 1.21's {@code HttpTexture.processLegacySkin} does the same steps;
 * with such a hook listed, a skin goes through the 1.12 processing of the shim instead (same result, with the hooks). A no-op without such a hook.
 */
@CoremodHook
@Mixin(HttpTexture.class)
public abstract class HttpTextureHookRender1122bMixin {
    @Inject(method = "processLegacySkin", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$coremodSkinProcessed(NativeImage image, CallbackInfoReturnable<NativeImage> cir) {
        if (!CoremodSitesRender1122b.Client.skinHooked() || image == null) return;
        NativeImage processed = CoremodSitesRender1122b.Client.processSkin(image);
        if (processed != null) cir.setReturnValue(processed);
    }
}
