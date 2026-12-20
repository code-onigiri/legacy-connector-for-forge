package legacyconnector.v1_12_2.git.jbredwards.fluidlogged_api.api.fluid;

import legacyconnector.v1_12_2.git.jbredwards.fluidlogged_api.api.block.IFluidloggable;
import legacyconnector.v1_12_2.git.jbredwards.fluidlogged_api.api.event.FluidloggableEvent;
import legacyconnector.v1_12_2.git.jbredwards.fluidlogged_api.api.util.FluidState;
import legacyconnector.v1_12_2.git.jbredwards.fluidlogged_api.api.util.FluidloggedUtils;
import legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import legacyconnector.v1_12_2.net.minecraft.world.IBlockAccess;
import legacyconnector.v1_12_2.net.minecraft.world.World;
import legacyconnector.v1_12_2.net.minecraftforge.common.MinecraftForge;
import legacyconnector.v1_12_2.net.minecraftforge.fml.common.eventhandler.Event;

/**
 * A fluid block's rules for being kept inside other blocks. Fluid blocks that do not implement it use {@link #DEFAULT} (the library made every
 * fluid block one). Whatever the answer, 1.21.1 only keeps water in blocks: {@link FluidState#isFluidloggable} checks that first.
 */
public interface IFluidloggableFluid {
    /** The rules of a fluid block that does not declare its own. */
    IFluidloggableFluid DEFAULT = new IFluidloggableFluid() {};

    default boolean isFluidloggableFluid(FluidState fluidState) {
        return fluidState.isValid() && !fluidState.getBlock().hasTileEntity(fluidState.getState());
    }

    default boolean isReplaceableByOther(World world, FluidState fluidState, FluidState other, boolean allowMatching) {
        if ((!allowMatching || !FluidloggedUtils.isCompatibleFluid(fluidState, other)) && !other.isSource()) {
            if (fluidState.isSource()) return false;
            int hereDensity = fluidState.withLevel(fluidState.getWrappedLevel(world)).getQuantaValue() * fluidState.getDensity();
            int otherDensity = other.withLevel(other.getWrappedLevel(world)).getQuantaValue() * other.getDensity();
            return allowMatching ? hereDensity <= otherDensity : hereDensity < otherDensity;
        }
        return true;
    }

    /**
     * Whether a block can hold this fluid: {@link FluidloggableEvent} decides when it has a result, else the block's own
     * {@link IFluidloggable} answer, else whether the block's modern form is waterloggable (stairs, slabs, fences, ... as on 1.21.1).
     */
    default boolean isStateFluidloggable(IBlockState state, IBlockAccess world, BlockPos pos, FluidState fluidState) {
        if (state.getBlock().isAir(state, world, pos) || state.getBlock() instanceof IFluidloggableFluid || FluidloggedUtils.isFluid(state)) return false;
        FluidloggableEvent event = new FluidloggableEvent(state, world, pos, fluidState);
        MinecraftForge.EVENT_BUS.post(event);
        if (event.getResult() != Event.Result.DEFAULT) return event.getResult() == Event.Result.ALLOW;
        if (state.getBlock() instanceof IFluidloggable fluidloggable) return fluidloggable.isFluidloggable(state, world, pos, fluidState);
        return dev.modding.legacyconnector.v1_12_2.compat.fluidlogged.FluidloggedBridge1122.modernWaterloggable(state);
    }
}
