package legacyconnector.v1_12_2.git.jbredwards.fluidlogged_api.api.event;

import legacyconnector.v1_12_2.git.jbredwards.fluidlogged_api.api.util.FluidState;
import legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import legacyconnector.v1_12_2.net.minecraft.world.World;
import legacyconnector.v1_12_2.net.minecraft.world.chunk.Chunk;
import legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidStack;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.eventhandler.Cancelable;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.eventhandler.Event;

/** Posted before a fluid is put into (or drained from) a block; handlers may change the fluid or the flags, or answer with a result. */
@Cancelable
@Event.HasResult
public class FluidloggedEvent extends Event {
    public final World world;
    public final Chunk chunk;
    public final BlockPos pos;
    public final IBlockState here;
    public FluidState fluidState;
    public boolean checkVaporize;
    public int blockFlags;

    public FluidloggedEvent(World world, Chunk chunk, BlockPos pos, IBlockState here, FluidState fluidState, boolean checkVaporize, int blockFlags) {
        this.world = world;
        this.chunk = chunk;
        this.pos = pos;
        this.here = here;
        this.fluidState = fluidState;
        this.checkVaporize = checkVaporize;
        this.blockFlags = blockFlags;
    }

    /** Whether the fluid boils away here (water in an ultra-warm dimension such as the Nether, when the fluid says it vaporizes). */
    public boolean doesVaporize() {
        if (!checkVaporize || fluidState.isEmpty()) return false;
        var level = world.mcc$levelObject();
        return level != null && level.dimensionType().ultraWarm() && fluidState.getFluid().doesVaporize(getFluidStack());
    }

    public FluidStack getFluidStack() {
        return fluidState.createFluidStack();
    }
}
