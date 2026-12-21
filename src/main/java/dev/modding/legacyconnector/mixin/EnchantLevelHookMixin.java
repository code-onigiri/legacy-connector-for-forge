package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Coremod hook sites (generic, {@code CoremodSitesWorld.LOOTING}, {@code SPARES_DAMAGE}): 1.7.10 coremods changed an entity's looting level and
 * whether unbreaking spared an item damage. No-ops without such hooks.
 */
@CoremodHook
@Mixin(EnchantmentHelper.class)
public abstract class EnchantLevelHookMixin {
    @ModifyReturnValue(method = "getEnchantmentLevel(Lnet/minecraft/world/item/enchantment/Enchantment;Lnet/minecraft/world/entity/LivingEntity;)I",
            at = @At("RETURN"), require = 0)
    private static int legacyconnector$coremodLevel(int level, Enchantment enchantment, LivingEntity entity) {
        return CoremodSitesWorld.LOOTING.listed() || CoremodSitesWorld.FORTUNE.listed() || CoremodSitesWorld.PLAYER_KILL.listed()
                ? CoremodSitesWorld.enchantLevel(Holder.direct(enchantment), entity, level) : level;
    }
}
