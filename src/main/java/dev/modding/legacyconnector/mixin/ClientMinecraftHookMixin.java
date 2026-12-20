package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.TextureManager;
import net.minecraft.sounds.Music;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Coremod hook sites of {@code Minecraft} (generic, {@link CoremodSitesClient#TEXTURE_TICK}, {@link CoremodSitesClient#MUSIC_TYPE}): a hook that stands
 * in for the texture manager's tick in {@code runTick}, and a hook that answers the background music type. No-ops without such hooks.
 */
@CoremodHook
@Mixin(Minecraft.class)
public abstract class ClientMinecraftHookMixin {
    @WrapOperation(method = "tick()V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/texture/TextureManager;tick()V"), require = 0)
    private void legacyconnector$coremodTextureTick(TextureManager manager, Operation<Void> original) {
        if (!CoremodSitesClient.TEXTURE_TICK.listed() || !CoremodSitesClient.textureTick(manager)) original.call(manager);
    }

    @Inject(method = "getSituationalMusic()Lnet/minecraft/sounds/Music;", at = @At("RETURN"), cancellable = true, require = 0)
    private void legacyconnector$coremodMusicType(CallbackInfoReturnable<Music> cir) {
        if (!CoremodSitesClient.MUSIC_TYPE.listed()) return;
        Music modern = cir.getReturnValue();
        Music chosen = CoremodSitesClient.music(modern);
        if (chosen != modern) cir.setReturnValue(chosen);
    }
}
