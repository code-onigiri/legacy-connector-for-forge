// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.farming;

import legacyconnector.v1_7_10.net.minecraftforge.common.util.ForgeDirection;

public enum FarmDirection {
    NORTH(ForgeDirection.NORTH), EAST(ForgeDirection.EAST), SOUTH(ForgeDirection.SOUTH), WEST(ForgeDirection.WEST);

    public static final FarmDirection[] VALUES = values();
    private final ForgeDirection forgeDirection;

    FarmDirection(ForgeDirection forgeDirection) {
        this.forgeDirection = forgeDirection;
    }

    public ForgeDirection getForgeDirection() {
        return forgeDirection;
    }

    public static FarmDirection getFarmDirection(ForgeDirection direction) {
        for (FarmDirection d : VALUES) if (d.forgeDirection == direction) return d;
        return null;
    }

    public static FarmDirection fromOrdinal(int ordinal) {
        return VALUES[ordinal];
    }
}
