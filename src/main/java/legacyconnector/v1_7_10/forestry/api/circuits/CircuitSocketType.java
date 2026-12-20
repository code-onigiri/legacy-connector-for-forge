// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.circuits;

public enum CircuitSocketType implements ICircuitSocketType {
    NONE("none"), FARM("forestry.farm"), ELECTRIC_ENGINE("forestry.electric.engine"), MACHINE("forestry.machine");

    private final String uid;

    CircuitSocketType(String uid) {
        this.uid = uid;
    }

    public String getUid() {
        return uid;
    }

    public boolean equals(ICircuitSocketType other) {
        return other != null && uid.equals(other.getUid());
    }
}
