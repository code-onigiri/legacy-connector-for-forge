package legacyconnector.v1_12_2.git.jbredwards.fluidlogged_api.api.fluid;

import legacyconnector.v1_12_2.git.jbredwards.fluidlogged_api.api.util.FluidState;
import legacyconnector.v1_12_2.net.minecraft.world.World;

/** A fluid block's flow cost (how far it spreads); read by {@link FluidState#getFlowCost}. */
public interface IFlowCostFluid {
    int getFlowCost(FluidState fluidState, World world);
}
