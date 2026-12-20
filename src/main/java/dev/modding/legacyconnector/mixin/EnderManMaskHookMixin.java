package dev.modding.legacyconnector.mixin;

import net.minecraft.world.entity.monster.EnderMan;
import net.minecraft.world.entity.player.Player;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Coremod hook site (generic, {@code CoremodSitesWorld.ENDER_MASK}): 1.7.10 coremods replaced the pumpkin check of
 * {@code EntityEnderman.shouldAttackPlayer} (masks and powers that keep endermen calm). A masked player is not looked at. A no-op without such a hook.
 */
@CoremodHook
@Mixin(EnderMan.class)
public abstract class EnderManMaskHookMixin {
    @Inject(method = "isLookingAtMe", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$coremodMask(Player player, CallbackInfoReturnable<Boolean> cir) {
        if (CoremodSitesWorld.ENDER_MASK.listed() && CoremodSitesWorld.enderMasked((EnderMan) (Object) this, player)) cir.setReturnValue(false);
    }
}
