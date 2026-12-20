// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.fuels;

import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;

public class FermenterFuel {
    public final ItemStack item;
    public final int fermentPerCycle;
    public final int burnDuration;

    public FermenterFuel(ItemStack item, int fermentPerCycle, int burnDuration) {
        this.item = item;
        this.fermentPerCycle = fermentPerCycle;
        this.burnDuration = burnDuration;
    }
}
