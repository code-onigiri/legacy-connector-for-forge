// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.farming;

import java.util.Collection;
import java.util.HashMap;

public class Farmables {
    /** Farm logic id (e.g. "farmArboreal") to the farmables mods add to it. */
    public static HashMap<String, Collection<IFarmable>> farmables = new HashMap<>();
}
