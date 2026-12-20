package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.client.resources.sounds.SoundInstance;
import net.minecraft.client.sounds.SoundEngine;
import net.minecraft.sounds.SoundSource;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Coremod hook sites of the sound engine (generic, {@link CoremodSitesClient#SOUND_VOLUME}, {@link CoremodSitesClient#SOUND_PITCH},
 * {@link CoremodSitesClient#SOUND_RANGE}): hooks that answer a playing sound's volume and pitch (1.7.10's {@code getNormalizedVolume} /
 * {@code getNormalizedPitch}, asked when a sound starts and every tick of a ticking sound) and the distance a sound is heard at. No-ops without such hooks.
 */
@CoremodHook
@Mixin(SoundEngine.class)
public abstract class ClientSoundEngineHookMixin {
    private static final String PLAY = "play(Lnet/minecraft/client/resources/sounds/SoundInstance;)V";

    /** Ticking sounds and volume slider changes. */
    @Inject(method = "calculateVolume(Lnet/minecraft/client/resources/sounds/SoundInstance;)F", at = @At("RETURN"), cancellable = true, require = 0)
    private void legacyconnector$coremodSoundVolume(SoundInstance sound, CallbackInfoReturnable<Float> cir) {
        if (!CoremodSitesClient.SOUND_VOLUME.listed()) return;
        float computed = cir.getReturnValueF();
        float volume = CoremodSitesClient.volume(sound, computed);
        if (volume != computed) cir.setReturnValue(volume);
    }

    /** A sound starting (play computes the volume from the sound's own volume and category). */
    @WrapOperation(method = PLAY, at = @At(value = "INVOKE", target = "Lnet/minecraft/client/sounds/SoundEngine;calculateVolume(FLnet/minecraft/sounds/SoundSource;)F"),
            require = 0)
    private float legacyconnector$coremodSoundVolumePlay(SoundEngine engine, float volume, SoundSource source, Operation<Float> original,
            @Local(argsOnly = true) SoundInstance sound) {
        float computed = original.call(engine, volume, source);
        return CoremodSitesClient.SOUND_VOLUME.listed() ? CoremodSitesClient.volume(sound, computed) : computed;
    }

    @Inject(method = "calculatePitch(Lnet/minecraft/client/resources/sounds/SoundInstance;)F", at = @At("RETURN"), cancellable = true, require = 0)
    private void legacyconnector$coremodSoundPitch(SoundInstance sound, CallbackInfoReturnable<Float> cir) {
        if (!CoremodSitesClient.SOUND_PITCH.listed()) return;
        float computed = cir.getReturnValueF();
        float pitch = CoremodSitesClient.pitch(sound, computed);
        if (pitch != computed) cir.setReturnValue(pitch);
    }

    /** {@code max(volume, 1) * attenuationDistance}: the factor scales the range to the hook's distance. */
    @WrapOperation(method = PLAY, at = @At(value = "INVOKE", target = "Ljava/lang/Math;max(FF)F"), require = 0)
    private float legacyconnector$coremodSoundRange(float a, float b, Operation<Float> original, @Local(argsOnly = true) SoundInstance sound) {
        float loudness = original.call(a, b);
        return CoremodSitesClient.SOUND_RANGE.listed() ? CoremodSitesClient.rangeFactor(sound, loudness) : loudness;
    }
}
