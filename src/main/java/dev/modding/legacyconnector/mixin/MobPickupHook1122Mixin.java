package dev.modding.legacyconnector.mixin;

import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesMore1122;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Coremod hook sites (generic, {@code CoremodSitesMore1122.PICKUP_KEEPS_DESPAWN}): 1.12.2 coremods keep a mob that equipped a picked-up stack from becoming persistent (it may still despawn). A no-op without such a hook.
 */
@CoremodHook
@Mixin(Mob.class)
public abstract class MobPickupHook1122Mixin {
    @Shadow private boolean persistenceRequired;
    @Unique private boolean legacyconnector$persistentBeforePickup;

    @Inject(method = "equipItemIfPossible", at = @At("HEAD"), require = 0)
    private void legacyconnector$coremodPickupStart(ItemStack stack, CallbackInfoReturnable<ItemStack> cir) {
        legacyconnector$persistentBeforePickup = persistenceRequired;
    }

    @Inject(method = "equipItemIfPossible", at = @At("RETURN"), require = 0)
    private void legacyconnector$coremodPickupKeepsDespawn(ItemStack stack, CallbackInfoReturnable<ItemStack> cir) {
        if (!CoremodSitesMore1122.PICKUP_KEEPS_DESPAWN.listed() || legacyconnector$persistentBeforePickup || !persistenceRequired) return;
        ItemStack equipped = cir.getReturnValue();
        if (equipped != null && !equipped.isEmpty() && CoremodSitesMore1122.pickupKeepsDespawn(equipped)) persistenceRequired = false;
    }
}
