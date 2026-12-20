// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.recipes;

import java.util.ArrayList;
import java.util.Collection;
import dev.modding.legacyconnector.compat.forestry.ForestryBridge;

public class RecipeManagers {
    public static Collection<ICraftingProvider> craftingProviders = new ArrayList<>();
    public static ICarpenterManager carpenterManager;
    public static ICentrifugeManager centrifugeManager;
    public static IFermenterManager fermenterManager;
    public static IMoistenerManager moistenerManager;
    public static ISqueezerManager squeezerManager;
    public static IStillManager stillManager;
    public static IFabricatorManager fabricatorManager;
    public static IFabricatorSmeltingManager fabricatorSmeltingManager;

    static {
        ForestryBridge.install();
    }
}
