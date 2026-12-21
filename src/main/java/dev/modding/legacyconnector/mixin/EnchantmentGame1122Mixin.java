package dev.modding.legacyconnector.mixin;

import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.enchantment.Enchantment;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesGame1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Coremod hook site (generic, {@code CoremodSitesGame1122.ENCHANTMENT_NAME}): 1.12.2 coremods answered an enchantment's name with its level
 * ({@code Enchantment.getTranslatedName}). The 1.20.1 name of an enchantment at a level is {@code Enchantment.getFullname}. A no-op without such hooks.
 */
@CoremodHook
@Mixin(Enchantment.class)
public abstract class EnchantmentGame1122Mixin {
    @Inject(method = "getFullname", at = @At("HEAD"), cancellable = true, require = 0)
    private void legacyconnector$coremodEnchantmentName(int level, CallbackInfoReturnable<Component> cir) {
        if (!CoremodSitesGame1122.ENCHANTMENT_NAME.listed()) return;
        Component name = CoremodSitesGame1122.enchantmentName(BuiltInRegistries.ENCHANTMENT.wrapAsHolder((Enchantment) (Object) this), level);
        if (name != null) cir.setReturnValue(name);
    }
}
