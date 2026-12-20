package dev.modding.legacyconnector.mixin;

import net.minecraft.world.Container;
import net.minecraft.world.inventory.Slot;
import dev.modding.legacyconnector.mixinplugin.CoremodHook;
import dev.modding.legacyconnector.v1_12_2.bridge.CoremodSitesModern1122b;
import org.spongepowered.asm.mixin.Mixin;

/**
 * Coremod hook site (generic, {@code CoremodSitesModern1122b.BREWING_FUEL_LIMIT}): 1.12.2 coremods answer the stack limit of the brewing stand's fuel
 * slot ({@code ContainerBrewingStand$Fuel.getSlotStackLimit}, 1.21's {@code BrewingStandMenu$FuelSlot}, which has no limit of its own: one is added
 * that keeps the inherited value without such a hook).
 */
@CoremodHook
@Mixin(targets = "net.minecraft.world.inventory.BrewingStandMenu$FuelSlot")
public abstract class BrewingFuelSlotHookModern1122bMixin extends Slot {
    private BrewingFuelSlotHookModern1122bMixin(Container container, int slot, int x, int y) {
        super(container, slot, x, y);
    }

    @Override
    public int getMaxStackSize() {
        return legacyconnector$coremodModernBrewingFuelLimit(super.getMaxStackSize());
    }

    private static int legacyconnector$coremodModernBrewingFuelLimit(int value) {
        return CoremodSitesModern1122b.BREWING_FUEL_LIMIT.listed() ? CoremodSitesModern1122b.brewingFuelLimit(value) : value;
    }
}
