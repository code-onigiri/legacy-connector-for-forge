package dev.modding.legacyconnector.mixin;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesR9E1122;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Coremod hook site (generic, {@code CoremodSitesR9E1122.WORKBENCH_VALUE}/{@code WORKBENCH_ACT}): 1.12.2 coremods hooked the crafting table container's
 * constructor (given the world and the table's position; a value answer kept in a field the transformer added to the container). 1.21's crafting menu
 * runs them once it is made, with its level and position (server side; the client's menu has none). A no-op without such a hook.
 */
@CoremodHook
@Mixin(CraftingMenu.class)
public abstract class CraftingMenuHook1122r9EMixin {
    @Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V", at = @At("TAIL"), require = 0)
    private void legacyconnector$coremodR9eWorkbenchMade(int containerId, Inventory playerInventory, ContainerLevelAccess access, CallbackInfo ci) {
        if (!CoremodSitesR9E1122.workbenchListed()) return;
        CoremodSitesR9E1122.menuMade(this, access);
    }
}
