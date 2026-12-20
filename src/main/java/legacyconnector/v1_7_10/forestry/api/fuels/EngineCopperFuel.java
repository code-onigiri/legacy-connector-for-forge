// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.fuels;

import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;

public class EngineCopperFuel {
    public final ItemStack fuel;
    public final int powerPerCycle;
    public final int burnDuration;

    public EngineCopperFuel(ItemStack fuel, int powerPerCycle, int burnDuration) {
        this.fuel = fuel;
        this.powerPerCycle = powerPerCycle;
        this.burnDuration = burnDuration;
    }
}
