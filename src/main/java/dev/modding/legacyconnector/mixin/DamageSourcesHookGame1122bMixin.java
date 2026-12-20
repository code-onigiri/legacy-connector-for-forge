package dev.modding.legacyconnector.mixin;

import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.entity.player.Player;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesGame1122b;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Coremod hook site (generic, {@code CoremodSitesGame1122b.PLAYER_DAMAGE_SOURCE}): 1.12.2 coremods answer the damage source of a player's attack
 * ({@code DamageSource.causePlayerDamage}; null keeps the plain one). A no-op without such a hook.
 */
@CoremodHook
@Mixin(DamageSources.class)
public abstract class DamageSourcesHookGame1122bMixin {
    @Inject(method = "playerAttack", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$coremodG2bPlayerDamage(Player player, CallbackInfoReturnable<DamageSource> cir) {
        if (!CoremodSitesGame1122b.PLAYER_DAMAGE_SOURCE.listed()) return;
        DamageSource source = CoremodSitesGame1122b.playerDamage(player);
        if (source != null) cir.setReturnValue(source);
    }
}
