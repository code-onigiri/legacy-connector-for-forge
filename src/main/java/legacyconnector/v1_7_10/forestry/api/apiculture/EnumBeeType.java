// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.apiculture;

import java.util.Locale;
import legacyconnector.v1_7_10.forestry.api.genetics.ISpeciesType;

public enum EnumBeeType implements ISpeciesType {
    DRONE, PRINCESS, QUEEN, LARVAE, NONE;

    public static final EnumBeeType[] VALUES = values();
    private final String name;

    EnumBeeType() {
        this.name = toString().toLowerCase(Locale.ENGLISH);
    }

    public String getName() {
        return name;
    }

    public static EnumBeeType fromOrdinal(int ordinal) {
        return VALUES[ordinal];
    }
}
