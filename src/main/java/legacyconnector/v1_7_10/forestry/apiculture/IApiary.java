// Forestry 4.x internal class that add-ons (Magic Bees) extend or call; re-implemented for the Forestry bridge (compat/forestry).
package legacyconnector.v1_7_10.forestry.apiculture;

/** Forestry 4's apiary housing: a bee housing whose inventory wears out frames. */
public interface IApiary extends legacyconnector.v1_7_10.forestry.api.apiculture.IBeeHousing {
    legacyconnector.v1_7_10.forestry.apiculture.inventory.IApiaryInventory getApiaryInventory();
}
