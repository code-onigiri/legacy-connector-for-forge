package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.sugar.Local;
import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;

/** ExU assigns the result to mainInventory[slot], which is a snapshot on modern inventories. */
@Pseudo
@Mixin(targets = "com.rwtema.extrautils.EventHandlerSiege", remap = false)
abstract class ExtraUtilitiesSigilInventoryMixin {
    @ModifyExpressionValue(method = "upgradeSigil", at = @At(value = "INVOKE",
            target = "Lcom/rwtema/extrautils/item/ItemDivisionSigil;newStableSigil()Llegacyconnector/v1_7_10/net/minecraft/item/ItemStack;"))
    private static ItemStack legacyconnector$storeSigil(ItemStack result, EntityPlayer player, @Local(index = 1) int slot) {
        player.inventory.setInventorySlotContents(slot, result);
        return result;
    }
}
