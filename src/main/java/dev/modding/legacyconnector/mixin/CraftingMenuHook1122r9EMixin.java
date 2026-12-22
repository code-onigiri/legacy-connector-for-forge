package dev.modding.legacyconnector.mixin;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.CraftingMenu;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesR9E1122;
import dev.modding.legacyconnector.v1_12_2.bridge.Crafting1122;
import dev.modding.legacyconnector.v1_12_2.bridge.EntityBridge1122;
import dev.modding.legacyconnector.v1_12_2.bridge.WorldBridge1122;
import legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_12_2.net.minecraft.inventory.ContainerWorkbench;
import legacyconnector.v1_12_2.net.minecraft.inventory.InventoryCrafting;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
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
public abstract class CraftingMenuHook1122r9EMixin implements Crafting1122.Workbench {
    @Shadow @Final private ContainerLevelAccess access;
    @Shadow @Final private Player player;
    @Unique private InventoryCrafting legacyconnector$grid;

    @Override
    public InventoryCrafting legacyconnector$workbenchGrid() {
        if (legacyconnector$grid == null) {
            access.execute((level, pos) -> {
                if (EntityBridge1122.wrap(player) instanceof EntityPlayer owner) {
                    legacyconnector$grid = ContainerWorkbench.mcc$view(owner, WorldBridge1122.wrap(level), BlockPos.mcc$of(pos)).craftMatrix;
                }
            });
        }
        return legacyconnector$grid;
    }
    @Inject(method = "<init>(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/inventory/ContainerLevelAccess;)V", at = @At("TAIL"), require = 0)
    private void legacyconnector$coremodR9eWorkbenchMade(int containerId, Inventory playerInventory, ContainerLevelAccess access, CallbackInfo ci) {
        if (!CoremodSitesR9E1122.workbenchListed()) return;
        CoremodSitesR9E1122.menuMade(this, access);
    }
}
