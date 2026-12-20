package dev.modding.legacyconnector.mixin;

import net.minecraft.world.entity.vehicle.AbstractMinecartContainer;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesGame1122;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Coremod hook sites (generic, {@code CoremodSitesGame1122.CHEST_STACK_LIMIT/CART_STACK_LIMIT}): 1.12.2 coremods answered the stack limit of chests and
 * container minecarts ({@code TileEntityChest/EntityMinecartContainer.getInventoryStackLimit}, the constant 64). The game's chests and container minecarts
 * take {@code Container.getMaxStackSize}'s default; this gives them the method, which answers that default (99) unless such a hook is there.
 */
@CoremodHook
@Mixin({ChestBlockEntity.class, AbstractMinecartContainer.class})
public abstract class ChestStackLimitGame1122Mixin {
    /** Container.getMaxStackSize, merged into the targets (neither declares it). */
    public int getMaxStackSize() {
        return legacyconnector$coremodStackLimit();
    }

    private int legacyconnector$coremodStackLimit() {
        if (!CoremodSitesGame1122.CHEST_STACK_LIMIT.listed() && !CoremodSitesGame1122.CART_STACK_LIMIT.listed()) return 99; // Container.getMaxStackSize()'s default
        return CoremodSitesGame1122.containerStackLimit(this);
    }
}
