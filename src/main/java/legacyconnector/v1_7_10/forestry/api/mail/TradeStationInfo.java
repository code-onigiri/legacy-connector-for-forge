// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.mail;

import com.mojang.authlib.GameProfile;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;

public class TradeStationInfo {
    public final IMailAddress address;
    public final GameProfile owner;
    public final ItemStack tradegood;
    public final ItemStack[] required;
    public final IPostalState state;

    public TradeStationInfo(IMailAddress address, GameProfile owner, ItemStack tradegood, ItemStack[] required, IPostalState state) {
        this.address = address;
        this.owner = owner;
        this.tradegood = tradegood;
        this.required = required;
        this.state = state;
    }
}
