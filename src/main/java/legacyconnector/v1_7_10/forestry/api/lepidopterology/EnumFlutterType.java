// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.lepidopterology;

import legacyconnector.v1_7_10.forestry.api.genetics.ISpeciesType;

public enum EnumFlutterType implements ISpeciesType {
    BUTTERFLY, SERUM, CATERPILLAR, NONE;

    public static final EnumFlutterType[] VALUES = values();
}
