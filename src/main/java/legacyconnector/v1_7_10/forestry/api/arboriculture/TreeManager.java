// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.arboriculture;

import dev.modding.legacyconnector.compat.forestry.ForestryBridge;

public class TreeManager {
    public static ITreeRoot treeRoot;
    public static IWoodItemAccess woodItemAccess;
    public static ITreeFactory treeFactory;
    public static ITreeMutationFactory treeMutationFactory;

    static {
        ForestryBridge.install();
    }
}
