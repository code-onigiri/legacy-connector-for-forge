// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.storage;

import java.util.ArrayList;
import java.util.HashMap;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import dev.modding.legacyconnector.compat.forestry.ForestryBridge;

public class BackpackManager {
    /** 0 miner, 1 digger, 2 forester, 3 hunter, 4 adventurer, 5 builder: items each Forestry backpack picks up. */
    @SuppressWarnings("unchecked")
    public static ArrayList<ItemStack>[] backpackItems = new ArrayList[] {new ArrayList<>(), new ArrayList<>(), new ArrayList<>(),
            new ArrayList<>(), new ArrayList<>(), new ArrayList<>()};
    public static IBackpackInterface backpackInterface;
    /** Forestry's own backpack definitions by key ("miner", "digger", ...). */
    public static HashMap<String, IBackpackDefinition> definitions = new HashMap<>();

    static {
        ForestryBridge.install();
    }
}
