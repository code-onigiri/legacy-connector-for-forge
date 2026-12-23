package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import dev.modding.legacyconnector.core.LegacyMods;
import dev.modding.legacyconnector.v1_12_2.bridge.EnchantmentGetters1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Applies the 1.12.2 fire-protection getter at the 1.20.1 damage-dampening call. */
@Mixin(Entity.class)
public abstract class EntityFireProtection1122Mixin {
    @ModifyExpressionValue(method = "setSecondsOnFire", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/enchantment/ProtectionEnchantment;getFireAfterDampener(Lnet/minecraft/world/entity/LivingEntity;I)I"), require = 0)
    private int legacyconnector$hookedBurning(int modern, @Local(argsOnly = true) int seconds) {
        if (!LegacyMods.hasFamily("1.12.2") || !((Object) this instanceof LivingEntity entity)) return modern;
        return EnchantmentGetters1122.burning(entity, seconds * 20, modern);
    }
}
