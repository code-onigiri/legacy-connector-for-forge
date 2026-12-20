// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.mail;

import java.util.Locale;

public enum EnumAddressee {
    PLAYER, TRADER;

    public static EnumAddressee fromString(String type) {
        for (EnumAddressee a : values()) if (a.toString().equalsIgnoreCase(type)) return a;
        return null;
    }

    @Override
    public String toString() {
        return super.toString().toLowerCase(Locale.ENGLISH);
    }
}
