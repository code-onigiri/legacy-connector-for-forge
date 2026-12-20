package dev.modding.legacyconnector.mixin;

import net.minecraft.sounds.SoundEvent;
import net.minecraft.world.item.FlintAndSteelItem;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesMobs;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyArg;

/**
 * Coremod hook site (generic, {@code CoremodSitesMobs.FLINT_SOUND}): 1.7.10 coremods stood in for the {@code "fire.ignite"} sound name of
 * {@code ItemFlintAndSteel.onItemUse}. Its place is the sound of both {@code playSound} calls of {@code FlintAndSteelItem.useOn} (fire and lit
 * campfire/candle). A no-op without such a hook.
 */
@CoremodHook
@Mixin(FlintAndSteelItem.class)
public abstract class FlintSoundHookMixin {
    @ModifyArg(method = "useOn", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/level/Level;playSound(Lnet/minecraft/world/entity/player/Player;Lnet/minecraft/core/BlockPos;Lnet/minecraft/sounds/SoundEvent;Lnet/minecraft/sounds/SoundSource;FF)V"), index = 2, require = 0)
    private SoundEvent legacyconnector$coremodFlintSound(SoundEvent sound) {
        return CoremodSitesMobs.FLINT_SOUND.listed() ? CoremodSitesMobs.flintSound(sound) : sound;
    }
}
