// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.arboriculture;

import legacyconnector.v1_7_10.forestry.api.genetics.ISpeciesType;

public enum EnumGermlingType implements ISpeciesType {
    SAPLING("sapling"), BLOSSOM("blossom"), POLLEN("pollen"), GERMLING("germling"), NONE("none");

    public static final EnumGermlingType[] VALUES = values();
    private final String name;

    EnumGermlingType(String name) {
        this.name = name;
    }

    public String getName() {
        return name;
    }
}
