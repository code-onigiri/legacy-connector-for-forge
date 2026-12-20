package legacyconnector.v1_12_2.git.jbredwards.fluidlogged_api.api.block;

import legacyconnector.v1_12_2.git.jbredwards.fluidlogged_api.api.util.FluidState;
import legacyconnector.v1_12_2.git.jbredwards.fluidlogged_api.api.util.FluidloggedUtils;
import legacyconnector.v1_12_2.net.minecraft.block.state.BlockFaceShape;
import legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState;
import legacyconnector.v1_12_2.net.minecraft.util.EnumActionResult;
import legacyconnector.v1_12_2.net.minecraft.util.EnumFacing;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import legacyconnector.v1_12_2.net.minecraft.world.IBlockAccess;
import legacyconnector.v1_12_2.net.minecraft.world.World;
import legacyconnector.v1_12_2.net.minecraftforge.fluids.Fluid;
import dev.modding.legacyconnector.v1_12_2.compat.fluidlogged.FluidloggedBridge1122;

/**
 * A block that can hold a fluid. A mod block implementing it is hosted by a waterloggable modern block (it carries
 * {@code BlockStateProperties.WATERLOGGED} beside its metadata, see {@code compat.fluidlogged.FluidloggableBlock1122}): buckets, flowing
 * water, sponges and rendering treat it as a waterlogged block, and these callbacks decide whether it takes or gives up the water.
 */
public interface IFluidloggable {
    default boolean isFluidloggable(IBlockState state, World world, BlockPos pos) {
        return true;
    }

    default boolean isFluidValid(IBlockState state, World world, BlockPos pos, Fluid fluid) {
        return isFluidloggable(state, world, pos);
    }

    default boolean isFluidloggable(IBlockState state, IBlockAccess access, BlockPos pos, FluidState fluidState) {
        World world = FluidloggedBridge1122.world(access);
        if (fluidState.isEmpty()) return isFluidloggable(state, world, pos);
        return fluidState.isSource() ? isFluidValid(state, world, pos, fluidState.getFluid())
                : FluidloggedUtils.canFluidOccupy(state.getActualState(access, pos), access, pos, fluidState) && isFluidValid(state, world, pos, fluidState.getFluid());
    }

    default boolean canFluidFlow(IBlockAccess world, BlockPos pos, IBlockState here, EnumFacing side) {
        return here.getBlockFaceShape(world, pos, side) != BlockFaceShape.SOLID;
    }

    /** Asked by mods' own renderers; the modern renderer draws a waterlogged block's water itself. */
    default boolean shouldFluidRender(IBlockAccess world, BlockPos pos, IBlockState here, FluidState fluidState) {
        return true;
    }

    default EnumActionResult onFluidChange(World world, BlockPos pos, IBlockState here, FluidState newFluid, int blockFlags) {
        return newFluid.isEmpty() ? onFluidDrain(world, pos, here, blockFlags) : onFluidFill(world, pos, here, newFluid, blockFlags);
    }

    default EnumActionResult onFluidFill(World world, BlockPos pos, IBlockState here, FluidState newFluid, int blockFlags) {
        return EnumActionResult.PASS;
    }

    default EnumActionResult onFluidDrain(World world, BlockPos pos, IBlockState here, int blockFlags) {
        return EnumActionResult.PASS;
    }

    default boolean overrideApplyDefaultsSetting() {
        return false;
    }
}
