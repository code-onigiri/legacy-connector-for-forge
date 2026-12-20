package legacyconnector.v1_12_2.git.jbredwards.fluidlogged_api.api.event;

import legacyconnector.v1_12_2.git.jbredwards.fluidlogged_api.api.util.FluidState;
import legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import legacyconnector.v1_12_2.net.minecraft.world.IBlockAccess;
import legacyconnector.v1_12_2.net.minecraft.world.World;
import legacyconnector.v1_12_2.net.minecraftforge.fluids.Fluid;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.eventhandler.Cancelable;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.eventhandler.Event;

/** Asks whether a block can hold a fluid; a result other than DEFAULT is the answer. */
@Cancelable
@Event.HasResult
public class FluidloggableEvent extends Event {
    public final IBlockState state;
    public final BlockPos pos;
    @Deprecated
    public final World world;
    public final IBlockAccess access;
    public final Fluid fluid;
    public final FluidState fluidState;

    public FluidloggableEvent(IBlockState stateIn, IBlockAccess accessIn, BlockPos posIn, FluidState fluidStateIn) {
        this.state = stateIn;
        this.pos = posIn;
        this.fluidState = fluidStateIn;
        this.fluid = fluidStateIn.getFluid();
        this.access = accessIn;
        this.world = dev.modding.legacyconnector.v1_12_2.compat.fluidlogged.FluidloggedBridge1122.world(accessIn);
    }
}
