package dev.modding.legacyconnector.mixin;

import net.minecraft.world.entity.player.Player;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSites1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/**
 * Coremod hook site (generic, {@code CoremodSites1122.HELMET_DAMAGE}): 1.12.2 coremods multiplied the damage a falling anvil or block does to the helmet
 * (in {@code EntityLivingBase.attackEntityFrom}) by a factor of their own. The modern game does that damage in {@code Player.hurtHelmet}; its amount is scaled
 * there. A no-op without such a hook.
 */
@CoremodHook
@Mixin(Player.class)
public abstract class PlayerHelmetDamageHookMixin {
    @ModifyVariable(method = "hurtHelmet", at = @At("HEAD"), argsOnly = true, require = 0)
    private float legacyconnector$coremodArmorDamage(float damageAmount) {
        return CoremodSites1122.HELMET_DAMAGE.listed() ? CoremodSites1122.helmetDamage((Player) (Object) this, damageAmount) : damageAmount;
    }
}
