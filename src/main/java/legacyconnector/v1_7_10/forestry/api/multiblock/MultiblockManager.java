// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.multiblock;

import dev.modding.legacyconnector.compat.forestry.ForestryBridge;

public class MultiblockManager {
    public static IMultiblockLogicFactory logicFactory;
    public static IFarmFertilizerRegistry farmFertilizerRegistry;

    static {
        ForestryBridge.install();
    }
}
