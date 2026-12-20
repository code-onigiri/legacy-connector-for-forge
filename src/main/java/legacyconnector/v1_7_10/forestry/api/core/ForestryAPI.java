// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.core;

import java.util.HashSet;
import java.util.Set;
import dev.modding.legacyconnector.compat.forestry.ForestryBridge;

public class ForestryAPI {
    public static Object instance;
    public static ITextureManager textureManager;
    public static IClimateManager climateManager;
    public static IGameMode activeMode;
    public static IForestryConstants forestryConstants;
    /** Forestry's plugin ids that are switched on; the bridge reports the ones the modern Forestry has. */
    public static Set<String> enabledPlugins = new HashSet<>();
    public static IErrorStateRegistry errorStateRegistry;

    static {
        ForestryBridge.install();
    }
}
