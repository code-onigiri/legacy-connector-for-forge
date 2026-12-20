package dev.modding.legacyconnector.mixin.compat;

import dev.modding.legacyconnector.compat.dragonapi.IdTrackerBiomes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * DragonAPI's ID collision check (postInit) sees the biome ids the layer gave moved biomes, not only the config values the mods recorded:
 * see {@link IdTrackerBiomes}.
 */
@Pseudo
@Mixin(targets = "Reika.DragonAPI.Auxiliary.Trackers.IDCollisionTracker", remap = false)
public abstract class DragonApiBiomeIdMixin {
    @Inject(method = "check", at = @At("HEAD"), require = 0, remap = false)
    private void legacyconnector$movedBiomeIds(CallbackInfo ci) {
        IdTrackerBiomes.beforeCheck(this);
    }
}
