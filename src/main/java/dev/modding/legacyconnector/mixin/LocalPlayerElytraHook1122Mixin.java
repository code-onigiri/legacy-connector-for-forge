package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.injection.At;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesMore1122;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Coremod hook sites (generic, {@code CoremodSitesMore1122.ELYTRA_STACK}, {@code ELYTRA_UPDATE_CLIENT}, {@code ELYTRA_START_CLIENT}): 1.12.2 coremods answer the stack worn as an elytra where the client checks whether to start gliding, and call hooks there. A no-op without such a hook.
 */
@CoremodHook
@Mixin(LocalPlayer.class)
public abstract class LocalPlayerElytraHook1122Mixin {
    @WrapOperation(method = "aiStep", at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/player/LocalPlayer;getItemBySlot(Lnet/minecraft/world/entity/EquipmentSlot;)Lnet/minecraft/world/item/ItemStack;"), require = 0)
    private ItemStack legacyconnector$coremodClientElytra(LocalPlayer self, EquipmentSlot slot, Operation<ItemStack> original) {
        ItemStack stack = original.call(self, slot);
        if (slot != EquipmentSlot.CHEST) return stack;
        if (CoremodSitesMore1122.ELYTRA_STACK.listed()) stack = CoremodSitesMore1122.elytraStack(self, stack);
        if (CoremodSitesMore1122.ELYTRA_UPDATE_CLIENT.listed()) CoremodSitesMore1122.entityFires(CoremodSitesMore1122.ELYTRA_UPDATE_CLIENT, self);
        if (CoremodSitesMore1122.ELYTRA_START_CLIENT.listed()) CoremodSitesMore1122.elytraStart(CoremodSitesMore1122.ELYTRA_START_CLIENT, self, stack);
        return stack;
    }
}
