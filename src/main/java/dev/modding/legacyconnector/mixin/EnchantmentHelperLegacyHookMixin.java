package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook sites (generic, {@code CoremodSitesWorld.MELEE_BONUS/MELEE_BONUS_LIVING/MELEE_KNOCKBACK/ARMOR_PROTECTION}): 1.7.10 coremods
 * added to the enchantment helper's melee damage bonus, melee knockback and armor protection points (mods with enchantment systems of their
 * own, such as weapon modifiers kept in item NBT). The modern totals get the difference the hooks make. Melee hits only for damage and
 * knockback (the entity that swung is the one that caused it); a no-op without such hooks.
 */
@CoremodHook
@Mixin(EnchantmentHelper.class)
public abstract class EnchantmentHelperLegacyHookMixin {
    @ModifyReturnValue(method = "modifyDamage", at = @At("RETURN"), require = 0)
    private static float legacyconnector$coremodMeleeDamage(float total, ServerLevel level, ItemStack tool, Entity target, DamageSource source, float damage) {
        if (!CoremodSitesWorld.MELEE_BONUS.listed() && !CoremodSitesWorld.MELEE_BONUS_LIVING.listed()) return total;
        return CoremodSitesWorld.meleeDamage(target, source, damage, total);
    }

    @ModifyReturnValue(method = "modifyKnockback", at = @At("RETURN"), require = 0)
    private static float legacyconnector$coremodKnockback(float total, ServerLevel level, ItemStack tool, Entity target, DamageSource source, float knockback) {
        if (!CoremodSitesWorld.MELEE_KNOCKBACK.listed()) return total;
        return CoremodSitesWorld.meleeKnockback(target, source, knockback, total);
    }

    @ModifyReturnValue(method = "getDamageProtection", at = @At("RETURN"), require = 0)
    private static float legacyconnector$coremodProtection(float total, ServerLevel level, LivingEntity entity, DamageSource source) {
        if (!CoremodSitesWorld.ARMOR_PROTECTION.listed()) return total;
        return CoremodSitesWorld.armorProtection(entity, source, total);
    }
}
