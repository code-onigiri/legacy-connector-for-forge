package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.enchantment.Enchantment;
import org.spongepowered.asm.mixin.injection.At;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesMore1122;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Coremod hook sites (generic, {@code CoremodSitesMore1122.ANVIL_MAX_LEVEL}): 1.12.2 coremods answer an enchantment's maximum level in the anvil ({@code ContainerRepair.updateRepairOutput}, both reads). A no-op without such a hook.
 */
@CoremodHook
@Mixin(AnvilMenu.class)
public abstract class AnvilMenuHook1122Mixin {
    @WrapOperation(method = "createResult", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/enchantment/Enchantment;getMaxLevel()I"), require = 0)
    private int legacyconnector$coremodAnvilMaxLevel(Enchantment enchantment, Operation<Integer> original) {
        int value = original.call(enchantment);
        return CoremodSitesMore1122.ANVIL_MAX_LEVEL.listed() ? CoremodSitesMore1122.anvilMaxLevel(enchantment, value) : value;
    }
}
