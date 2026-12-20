package legacyconnector.v1_12_2.git.jbredwards.fluidlogged_api.api.fluid;

import legacyconnector.v1_12_2.git.jbredwards.fluidlogged_api.api.util.FluidloggedUtils;
import legacyconnector.v1_12_2.net.minecraftforge.fluids.Fluid;

/** A fluid that counts as another one (its parent) where fluids meet. */
public interface ICompatibleFluid {
    Fluid getParentFluid();

    default boolean isCompatibleFluid(Fluid otherFluid) {
        return FluidloggedUtils.isCompatibleFluid(getParentFluid(), otherFluid);
    }

    default int getFluidCompatibility(Fluid otherFluid) {
        return isCompatibleFluid(otherFluid) ? 1 : 0;
    }
}
