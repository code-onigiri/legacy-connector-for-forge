package dev.modding.legacyconnector.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.CraftingContainer;
import net.minecraft.world.inventory.CraftingMenu;
import net.minecraft.world.inventory.ResultContainer;
import net.minecraft.world.level.Level;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesServer;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Coremod hook site (generic, {@code CoremodSitesServer.WORKBENCH_INIT}): 1.7.10 coremods ran a hook at the end of {@code ContainerWorkbench}'s
 * constructor (it sets up fields they added, such as the crafting player). For the 1.20.1 crafting table, legacy recipes matched during its
 * {@code slotChangedCraftingGrid} see a crafting table container view of the menu (one per menu, the hook run on it as on a new container) as their
 * grid's container. A no-op without such a hook.
 */
@CoremodHook
@Mixin(CraftingMenu.class)
public abstract class CraftingGridHookMixin {
    @WrapMethod(method = "slotChangedCraftingGrid", require = 0)
    private static void legacyconnector$coremodCraftingGrid(AbstractContainerMenu menu, Level level, Player player, CraftingContainer grid, ResultContainer result,
            Operation<Void> original) {
        if (!CoremodSitesServer.WORKBENCH_INIT.listed()) {
            original.call(menu, level, player, grid, result);
            return;
        }
        var previous = CoremodSitesServer.beginCrafting(menu, player, level);
        try {
            original.call(menu, level, player, grid, result);
        } finally {
            CoremodSitesServer.endCrafting(previous);
        }
    }
}
