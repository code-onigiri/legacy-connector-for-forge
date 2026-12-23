package legacyconnector.v1_12_2.mezz.jei.startup;

/**
 * JEI 4's (1.12.2) proxy. A plugin's own recipe transfer handler builds JEI's "move these items into the grid" packet and sends it here; the
 * layer carries it to the server, which moves the items in the player's open container as JEI 4's server did
 * ({@code RecipeTransfer1122}).
 */
public class ProxyCommon {
    public void sendPacketToServer(legacyconnector.v1_12_2.mezz.jei.network.packets.PacketJei packet) {
        if (packet instanceof legacyconnector.v1_12_2.mezz.jei.network.packets.PacketRecipeTransfer t) {
            dev.modding.legacyconnector.v1_12_2.bridge.RecipeTransfer1122.send(t.recipeMap, t.craftingSlots, t.inventorySlots, t.maxTransfer,
                    t.requireCompleteSets);
        }
    }
}
