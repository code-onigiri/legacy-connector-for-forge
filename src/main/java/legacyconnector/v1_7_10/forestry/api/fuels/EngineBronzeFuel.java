// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.fuels;

import legacyconnector.v1_7_10.net.minecraftforge.fluids.Fluid;

public class EngineBronzeFuel {
    public final Fluid liquid;
    public final int powerPerCycle;
    public final int burnDuration;
    public final int dissipationMultiplier;

    public EngineBronzeFuel(Fluid liquid, int powerPerCycle, int burnDuration, int dissipationMultiplier) {
        this.liquid = liquid;
        this.powerPerCycle = powerPerCycle;
        this.burnDuration = burnDuration;
        this.dissipationMultiplier = dissipationMultiplier;
    }
}
