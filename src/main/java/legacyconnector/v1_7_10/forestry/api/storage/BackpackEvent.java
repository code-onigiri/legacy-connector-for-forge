// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.storage;

import legacyconnector.v1_7_10.cpw.mods.fml.common.eventhandler.Event;
import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_7_10.net.minecraft.inventory.IInventory;

public abstract class BackpackEvent extends Event {
    public final EntityPlayer player;
    public final IBackpackDefinition backpackDefinition;
    public final IInventory backpackInventory;

    public BackpackEvent(EntityPlayer player, IBackpackDefinition backpackDefinition, IInventory backpackInventory) {
        this.player = player;
        this.backpackDefinition = backpackDefinition;
        this.backpackInventory = backpackInventory;
    }
}
