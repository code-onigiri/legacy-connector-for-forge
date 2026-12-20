package dev.modding.legacyconnector.mixin;

import net.minecraft.world.level.Level;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSites;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;

/**
 * Coremod hook site (generic, {@code CoremodSites.RAIN_STRENGTH}): 1.7.10 coremods put a hook into {@code World.getRainStrength} that answers for the
 * world (dimensions without rain). A no-op without such a hook.
 */
@CoremodHook
@Mixin(Level.class)
public abstract class LevelRainHookMixin {
    @Inject(method = "getRainLevel", at = @At("RETURN"), cancellable = true, require = 0)
    private void legacyconnector$coremodRain(float partialTick, CallbackInfoReturnable<Float> cir) {
        boolean legacy1710 = CoremodSites.RAIN_STRENGTH.listed();
        boolean legacy1122 = dev.modding.legacyconnector.v1_12_2.bridge.CoremodSites1122.RAIN_STRENGTH.listed();
        if (!legacy1710 && !legacy1122) return;
        float strength = cir.getReturnValueF();
        float changed = legacy1710 ? CoremodSites.rainStrength((Level) (Object) this, strength, partialTick) : strength;
        if (legacy1122) changed = dev.modding.legacyconnector.v1_12_2.bridge.CoremodSites1122.rainStrength((Level) (Object) this, changed, partialTick);
        if (changed != strength) cir.setReturnValue(changed);
    }
}
