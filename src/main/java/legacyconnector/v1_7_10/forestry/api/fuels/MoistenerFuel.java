// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.fuels;

import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;

public class MoistenerFuel {
    public final ItemStack item;
    public final ItemStack product;
    public final int moistenerValue;
    public final int stage;

    public MoistenerFuel(ItemStack item, ItemStack product, int stage, int moistenerValue) {
        this.item = item;
        this.product = product;
        this.stage = stage;
        this.moistenerValue = moistenerValue;
    }
}
