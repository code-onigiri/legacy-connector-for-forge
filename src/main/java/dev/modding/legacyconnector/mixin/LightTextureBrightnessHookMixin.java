package dev.modding.legacyconnector.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LightTexture;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSites1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;

/**
 * Coremod hook site (generic, {@code CoremodSites1122.WORLD_BRIGHTNESS}): 1.12.2 coremods replace the {@code World.getSunBrightness} call of
 * {@code EntityRenderer.updateLightmap} by a hook that answers for the world. A no-op without such a hook. Client only.
 */
@CoremodHook
@Mixin(LightTexture.class)
public abstract class LightTextureBrightnessHookMixin {
    @Redirect(method = "updateLightTexture", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/ClientLevel;getSkyDarken(F)F"), require = 0)
    private float legacyconnector$coremodSunBrightness(ClientLevel level, float partialTick) {
        float own = level.getSkyDarken(partialTick);
        return CoremodSites1122.WORLD_BRIGHTNESS.listed() ? CoremodSites1122.lightmapBrightness(level, own) : own;
    }
}
