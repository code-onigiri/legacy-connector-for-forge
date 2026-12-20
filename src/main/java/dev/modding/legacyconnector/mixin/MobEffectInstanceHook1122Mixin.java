package dev.modding.legacyconnector.mixin;

import net.minecraft.world.effect.MobEffectInstance;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesMore1122;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Coremod hook sites (generic, {@code CoremodSitesMore1122.EFFECT_PARTICLES}): 1.12.2 coremods answer whether a potion effect shows particles last thing in {@code PotionEffect.doesShowParticles}. A no-op without such a hook.
 */
@CoremodHook
@Mixin(MobEffectInstance.class)
public abstract class MobEffectInstanceHook1122Mixin {
    @Inject(method = "isVisible", at = @At("RETURN"), cancellable = true, require = 0)
    private void legacyconnector$coremodEffectParticles(CallbackInfoReturnable<Boolean> cir) {
        if (!CoremodSitesMore1122.EFFECT_PARTICLES.listed()) return;
        boolean value = cir.getReturnValueZ();
        boolean changed = CoremodSitesMore1122.effectParticles((MobEffectInstance) (Object) this, value);
        if (changed != value) cir.setReturnValue(changed);
    }
}
