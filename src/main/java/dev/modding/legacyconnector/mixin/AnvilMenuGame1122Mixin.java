package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.core.Holder;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesGame1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Coremod hook sites (generic, {@code CoremodSitesGame1122.ANVIL_FITS/ANVIL_COMPATIBLE/ANVIL_LEVEL}): 1.12.2 coremods answered, in
 * {@code ContainerRepair.updateRepairOutput}, whether an enchantment of the right input fits the left item, whether two enchantments combine, and the level
 * the result gets (in place of the cap at the maximum level). The same rules of {@code AnvilMenu.createResult}. A no-op without such hooks.
 */
@CoremodHook
@Mixin(AnvilMenu.class)
public abstract class AnvilMenuGame1122Mixin {
    @WrapOperation(method = "createResult", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/ItemStack;supportsEnchantment(Lnet/minecraft/core/Holder;)Z"), require = 0)
    private boolean legacyconnector$coremodAnvilFits(ItemStack stack, Holder<Enchantment> enchantment, Operation<Boolean> original) {
        boolean value = original.call(stack, enchantment);
        return CoremodSitesGame1122.ANVIL_FITS.listed() ? CoremodSitesGame1122.anvilFits(enchantment, stack, value) : value;
    }

    @WrapOperation(method = "createResult", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/world/item/enchantment/Enchantment;areCompatible(Lnet/minecraft/core/Holder;Lnet/minecraft/core/Holder;)Z"), require = 0)
    private boolean legacyconnector$coremodAnvilCompatible(Holder<Enchantment> added, Holder<Enchantment> onItem, Operation<Boolean> original) {
        boolean value = original.call(added, onItem);
        return CoremodSitesGame1122.ANVIL_COMPATIBLE.listed() ? CoremodSitesGame1122.anvilCompatible(onItem, added, value) : value;
    }

    @WrapOperation(method = "createResult", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/item/enchantment/Enchantment;getMaxLevel()I"), require = 0)
    private int legacyconnector$coremodAnvilLevelCap(Enchantment enchantment, Operation<Integer> original) {
        int value = original.call(enchantment);
        return CoremodSitesGame1122.ANVIL_LEVEL.listed() ? CoremodSitesGame1122.anvilCap(value) : value;
    }
}
