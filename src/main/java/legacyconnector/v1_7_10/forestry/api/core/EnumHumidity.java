// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.core;

public enum EnumHumidity {
    ARID("Arid"), NORMAL("Normal"), DAMP("Damp");

    public static final EnumHumidity[] VALUES = values();
    public final String name;

    EnumHumidity(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }

    public static EnumHumidity getFromValue(float rawHumidity) {
        if (rawHumidity > 0.85f) return DAMP;
        if (rawHumidity >= 0.3f) return NORMAL;
        return ARID;
    }
}
