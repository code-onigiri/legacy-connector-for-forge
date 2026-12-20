// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.storage;

import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_7_10.net.minecraft.inventory.IInventory;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;

public class BackpackStowEvent extends BackpackEvent {
    public final ItemStack stackToStow;

    public BackpackStowEvent(EntityPlayer player, IBackpackDefinition backpackDefinition, IInventory backpackInventory, ItemStack stackToStow) {
        super(player, backpackDefinition, backpackInventory);
        this.stackToStow = stackToStow;
    }
}
