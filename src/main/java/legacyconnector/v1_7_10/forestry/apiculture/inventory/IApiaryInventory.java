// Forestry 4.x internal class that add-ons (Magic Bees) extend or call; re-implemented for the Forestry bridge (compat/forestry).
package legacyconnector.v1_7_10.forestry.apiculture.inventory;

public interface IApiaryInventory extends legacyconnector.v1_7_10.forestry.api.apiculture.IBeeHousingInventory {
    void wearOutFrames(legacyconnector.v1_7_10.forestry.api.apiculture.IBeeHousing housing, int amount);
}
