package dev.modding.legacyconnector.mixin;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.renderer.texture.SpriteContents;
import net.minecraft.client.renderer.texture.SpriteTicker;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Coremod hook site of a sprite's animation (generic, {@link CoremodSitesSprite#SPRITE_LOADED}): the legacy animation section a 1.7.10 sprite-load hook put on
 * a legacy icon is kept on the sprite's contents, its tickers get a {@link CoremodSitesSprite.Driver}, and the driver uploads frames through the contents' own
 * upload. Sprites without one: one field read when their ticker is made.
 */
@CoremodHook
@Mixin(SpriteContents.class)
public abstract class ClientSpriteContentsHookMixin implements CoremodSitesSprite.Contents {
    @Shadow
    public NativeImage[] byMipLevel;

    @Shadow
    abstract void upload(int x, int y, int frameX, int frameY, NativeImage[] images);

    @Unique
    private volatile Object legacyconnector$legacyAnimation;

    @Override
    public Object legacyconnector$legacyAnimation() {
        return legacyconnector$legacyAnimation;
    }

    @Override
    public void legacyconnector$setLegacyAnimation(Object animation) {
        this.legacyconnector$legacyAnimation = animation;
    }

    @Override
    public void legacyconnector$uploadFrame(int x, int y, int frameX, int frameY) {
        upload(x, y, frameX, frameY, byMipLevel);
    }

    @Inject(method = "createTicker()Lnet/minecraft/client/renderer/texture/SpriteTicker;", at = @At("RETURN"), require = 0)
    private void legacyconnector$coremodSpriteTicker(CallbackInfoReturnable<SpriteTicker> cir) {
        if (legacyconnector$legacyAnimation != null && CoremodSitesSprite.SPRITE_LOADED.listed()) {
            CoremodSitesSprite.tickerCreated(this, cir.getReturnValue());
        }
    }
}
