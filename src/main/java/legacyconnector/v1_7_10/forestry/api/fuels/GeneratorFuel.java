// Forestry 4.x API (1.7.10), re-implemented for the Forestry bridge (LibraryBridges "forestry"); behaviour as in Forestry's own API.
package legacyconnector.v1_7_10.forestry.api.fuels;

import legacyconnector.v1_7_10.net.minecraftforge.fluids.FluidStack;

public class GeneratorFuel {
    public final FluidStack fuelConsumed;
    public final int eu;
    public final int rate;

    public GeneratorFuel(FluidStack fuelConsumed, int eu, int rate) {
        this.fuelConsumed = fuelConsumed;
        this.eu = eu;
        this.rate = rate;
    }
}
