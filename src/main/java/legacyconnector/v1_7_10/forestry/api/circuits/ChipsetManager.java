// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.circuits;

import dev.modding.legacyconnector.compat.forestry.ForestryBridge;

public class ChipsetManager {
    public static ISolderManager solderManager;
    public static ICircuitRegistry circuitRegistry;

    static {
        ForestryBridge.install();
    }
}
