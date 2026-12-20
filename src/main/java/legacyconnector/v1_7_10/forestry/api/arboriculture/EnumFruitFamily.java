// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.arboriculture;

import legacyconnector.v1_7_10.forestry.api.genetics.IFruitFamily;
import legacyconnector.v1_7_10.net.minecraft.util.StatCollector;

public enum EnumFruitFamily implements IFruitFamily {
    PRUNES("prunes", "Prunus domestica"), POMES("pomes", "Pomum"), JUNGLE("jungle", "Tropicus"), NUX("nuts", "Nux");

    private final String uid;
    private final String scientific;

    EnumFruitFamily(String uid, String scientific) {
        this.uid = uid;
        this.scientific = scientific;
    }

    public String getUID() {
        return "forestry." + uid;
    }

    public String getScientific() {
        return scientific;
    }

    public String getName() {
        return StatCollector.translateToLocal("for.family." + uid);
    }

    public String getDescription() {
        return StatCollector.translateToLocal("for.family." + uid + ".description");
    }
}
