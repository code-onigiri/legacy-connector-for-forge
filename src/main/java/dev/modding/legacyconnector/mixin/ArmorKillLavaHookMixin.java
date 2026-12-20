package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.LivingEntity;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook sites (generic, {@code CoremodSitesWorld.ARMOR_PIECE}, {@code PLAYER_KILL}): 1.7.10 coremods changed the armor points of worn legacy
 * armor and whether a player's kill counts for looting. No-ops without such hooks.
 */
@CoremodHook
@Mixin(LivingEntity.class)
public abstract class ArmorKillLavaHookMixin {
    @ModifyReturnValue(method = "getArmorValue", at = @At("RETURN"), require = 0)
    private int legacyconnector$coremodArmor(int value) {
        return CoremodSitesWorld.ARMOR_PIECE.listed() ? CoremodSitesWorld.armorValue((LivingEntity) (Object) this, value) : value;
    }

    @Inject(method = "dropAllDeathLoot", at = @At("HEAD"), require = 0)
    private void legacyconnector$coremodKillStart(ServerLevel level, DamageSource source, CallbackInfo ci) {
        if (CoremodSitesWorld.PLAYER_KILL.listed() && !CoremodSitesWorld.playerKill((LivingEntity) (Object) this, source)) CoremodSitesWorld.NO_LOOTING.set(Boolean.TRUE);
    }

    @Inject(method = "dropAllDeathLoot", at = @At("RETURN"), require = 0)
    private void legacyconnector$coremodKillEnd(ServerLevel level, DamageSource source, CallbackInfo ci) {
        CoremodSitesWorld.NO_LOOTING.set(Boolean.FALSE);
    }
}
