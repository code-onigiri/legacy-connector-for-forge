// Forestry 4.x internal class that add-ons (Magic Bees) extend or call; re-implemented for the Forestry bridge (compat/forestry).
package legacyconnector.v1_7_10.forestry.apiculture;

/** Forestry 4's apiary listener: equipment wear goes to the apiary's frames. */
public class ApiaryBeeListener extends legacyconnector.v1_7_10.forestry.api.apiculture.DefaultBeeListener {
    private final IApiary apiary;

    public ApiaryBeeListener(IApiary apiary) {
        this.apiary = apiary;
    }

    @Override
    public void wearOutEquipment(int amount) {
        apiary.getApiaryInventory().wearOutFrames(apiary, amount);
    }
}
