package dev.modding.legacyconnector.mixin;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesGame1122b;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * Coremod hook sites (generic, {@code CoremodSitesGame1122b.ENDER_CHEST_SIZE}, {@code MINECART_CHEST_SIZE}): the chest screen of an ender chest or chest
 * minecart whose size a hook changed shows as many rows as it has (1.12's chest container took its rows from the inventory). A no-op without such a hook.
 */
@CoremodHook
@Mixin(ChestMenu.class)
public abstract class ChestMenuHookGame1122bMixin {
    @Inject(method = "threeRows(ILnet/minecraft/world/entity/player/Inventory;Lnet/minecraft/world/Container;)Lnet/minecraft/world/inventory/ChestMenu;",
            at = @At("HEAD"), cancellable = true, require = 0)
    private static void legacyconnector$coremodG2bChestRows(int id, Inventory inventory, Container container, CallbackInfoReturnable<ChestMenu> cir) {
        if (!CoremodSitesGame1122b.ENDER_CHEST_SIZE.listed() && !CoremodSitesGame1122b.MINECART_CHEST_SIZE.listed()) return;
        ChestMenu menu = CoremodSitesGame1122b.chestMenu(id, inventory, container);
        if (menu != null) cir.setReturnValue(menu);
    }
}
