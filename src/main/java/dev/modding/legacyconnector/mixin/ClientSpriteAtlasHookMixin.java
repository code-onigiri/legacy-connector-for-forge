package dev.modding.legacyconnector.mixin;

import net.minecraft.client.renderer.texture.SpriteLoader;
import net.minecraft.client.renderer.texture.TextureAtlas;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesSprite;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook site of 1.7.10's sprite load (generic, {@link CoremodSitesSprite#SPRITE_LOADED}): the legacy icons of the block atlas loaded as modern sprites,
 * offered to the hooks when the atlas is uploaded (render thread), before the atlas makes its animation tickers. A no-op without such a hook.
 */
@CoremodHook
@Mixin(TextureAtlas.class)
public abstract class ClientSpriteAtlasHookMixin {
    @Inject(method = "upload(Lnet/minecraft/client/renderer/texture/SpriteLoader$Preparations;)V", at = @At("HEAD"), require = 0)
    private void legacyconnector$coremodSpriteLoad(SpriteLoader.Preparations preparations, CallbackInfo ci) {
        if (CoremodSitesSprite.SPRITE_LOADED.listed()) CoremodSitesSprite.atlasUpload((TextureAtlas) (Object) this, preparations);
    }
}
