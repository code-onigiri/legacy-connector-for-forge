// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.apiculture.hives;

import dev.modding.legacyconnector.compat.forestry.ForestryBridge;

public class HiveManager {
    public static IHiveRegistry hiveRegistry;
    public static IHiveGenHelper genHelper;

    static {
        ForestryBridge.install();
    }
}
