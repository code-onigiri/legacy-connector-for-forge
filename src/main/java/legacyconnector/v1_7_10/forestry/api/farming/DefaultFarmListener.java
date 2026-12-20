// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.farming;

import java.util.Collection;

public class DefaultFarmListener implements IFarmListener {
    public boolean beforeCropHarvest(ICrop crop) {
        return false;
    }

    public void afterCropHarvest(Collection harvested, ICrop crop) {}

    public void hasCollected(Collection collected, IFarmLogic logic) {}

    public void hasCultivated(IFarmLogic logic, int x, int y, int z, FarmDirection direction, int extent) {}

    public void hasScheduledHarvest(Collection harvest, IFarmLogic logic, int x, int y, int z, FarmDirection direction, int extent) {}

    public boolean cancelTask(IFarmLogic logic, FarmDirection direction) {
        return false;
    }
}
