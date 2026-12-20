package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.MusicManager;
import net.minecraft.client.sounds.SoundManager;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesClientGui;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook site of 1.7.10's {@code MusicTicker.update} music start (generic, {@link CoremodSitesClientGui#MUSIC_PLAY}): the play call of
 * {@code MusicManager.startPlaying}; a hook that ran stands in for it (it plays the music itself, or holds it back). No-op without such hooks.
 */
@CoremodHook
@Mixin(MusicManager.class)
public abstract class ClientGuiMusicHookMixin {
    @Shadow
    private int nextSongDelay;

    @WrapOperation(method = "startPlaying(Lnet/minecraft/sounds/Music;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/SoundManager;play(Lnet/minecraft/client/resources/sounds/SoundInstance;)V"), require = 0)
    private void legacyconnector$coremodMusicStarted(SoundManager manager, SoundInstance music, Operation<Void> original) {
        if (CoremodSitesClientGui.MUSIC_PLAY.listed() && CoremodSitesClientGui.musicStarted(music, nextSongDelay)) return;
        original.call(manager, music);
    }
}
