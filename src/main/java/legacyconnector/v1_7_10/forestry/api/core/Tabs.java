// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.core;

import legacyconnector.v1_7_10.net.minecraft.creativetab.CreativeTabs;
import dev.modding.legacyconnector.compat.forestry.ForestryBridge;

public class Tabs {
    public static CreativeTabs tabApiculture;
    public static CreativeTabs tabArboriculture;
    public static CreativeTabs tabLepidopterology;

    static {
        ForestryBridge.install();
    }
}
