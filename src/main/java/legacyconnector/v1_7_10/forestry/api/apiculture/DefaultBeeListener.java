// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.apiculture;

import legacyconnector.v1_7_10.forestry.api.genetics.IIndividual;

public class DefaultBeeListener implements IBeeListener {
    public void wearOutEquipment(int amount) {}

    public void onQueenDeath() {}

    public boolean onPollenRetrieved(IIndividual pollen) {
        return false;
    }
}
