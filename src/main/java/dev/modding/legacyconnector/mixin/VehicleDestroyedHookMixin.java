package dev.modding.legacyconnector.mixin;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.vehicle.AbstractMinecart;
import net.minecraft.world.entity.vehicle.Boat;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSites1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;

/**
 * Coremod hook sites (generic, {@code CoremodSites1122.BOAT_DROPS}, {@code MINECART_DROPS}): 1.12.2 coremods put a hook after the item a destroyed boat
 * or minecart dropped (to drop what was attached to it as well). No-ops without such hooks.
 */
@CoremodHook
@Mixin(Boat.class)
public abstract class VehicleDestroyedHookMixin {
    @Inject(method = "destroy(Lnet/minecraft/world/damagesource/DamageSource;)V", at = @At("TAIL"), require = 0)
    private void legacyconnector$coremodVehicleDestroyed(DamageSource source, CallbackInfo ci) {
        if (CoremodSites1122.BOAT_DROPS.listed() || CoremodSites1122.MINECART_DROPS.listed()) CoremodSites1122.vehicleDestroyed((Entity) (Object) this);
    }
}
