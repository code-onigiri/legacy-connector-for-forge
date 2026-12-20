package dev.modding.legacyconnector.mixin;

import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook site of a sprite's animation step (generic, {@link CoremodSitesSprite#SPRITE_LOADED}): a ticker whose sprite a 1.7.10 sprite-load hook gave
 * another animation section asks that section which strip frame comes next (1.7.10's updateAnimation) instead of vanilla's baked frame list. Render thread;
 * every other ticker: one field read and null check.
 */
@CoremodHook
@Mixin(targets = "net.minecraft.client.renderer.texture.SpriteContents$Ticker")
public abstract class ClientSpriteTickerHookMixin implements CoremodSitesSprite.Ticker {
    @Unique
    private CoremodSitesSprite.Driver legacyconnector$driver;

    @Override
    public void legacyconnector$setDriver(CoremodSitesSprite.Driver driver) {
        this.legacyconnector$driver = driver;
    }

    @Inject(method = "tickAndUpload(II)V", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$coremodSpriteTick(int x, int y, CallbackInfo ci) {
        CoremodSitesSprite.Driver driver = legacyconnector$driver;
        if (driver != null && driver.tick(x, y)) ci.cancel();
    }
}
