package legacyconnector.v1_12_2.git.jbredwards.fluidlogged_api.api.block;

import legacyconnector.v1_12_2.git.jbredwards.fluidlogged_api.api.util.FluidState;
import legacyconnector.v1_12_2.git.jbredwards.fluidlogged_api.api.util.FluidloggedUtils;
import legacyconnector.v1_12_2.net.minecraft.block.BlockBush;
import legacyconnector.v1_12_2.net.minecraft.block.material.MapColor;
import legacyconnector.v1_12_2.net.minecraft.block.material.Material;
import legacyconnector.v1_12_2.net.minecraft.block.state.IBlockState;
import legacyconnector.v1_12_2.net.minecraft.util.EnumActionResult;
import legacyconnector.v1_12_2.net.minecraft.util.math.BlockPos;
import legacyconnector.v1_12_2.net.minecraft.world.IBlockAccess;
import legacyconnector.v1_12_2.net.minecraft.world.World;
import legacyconnector.v1_12_2.net.minecraftforge.fluids.Fluid;
import legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidRegistry;
import dev.modding.legacyconnector.v1_12_2.compat.fluidlogged.FluidloggedBridge1122;

/** A plant that lives inside its fluid (water by default): placed only where the fluid is, broken when the fluid goes. */
public abstract class BlockWaterloggedPlant extends BlockBush implements IFluidloggable {
    protected Fluid parentFluid = FluidRegistry.WATER;

    protected BlockWaterloggedPlant(Material materialIn) {
        this(materialIn, materialIn.getMaterialMapColor());
    }

    protected BlockWaterloggedPlant(Material materialIn, MapColor mapColorIn) {
        super(materialIn, mapColorIn);
    }

    @Override
    public boolean canPlaceBlockAt(World worldIn, BlockPos pos) {
        FluidState fluidState = FluidloggedUtils.getFluidState(worldIn, pos);
        return fluidState.isFluidloggable() && isFluidloggable(getDefaultState(), worldIn, pos, fluidState) && super.canPlaceBlockAt(worldIn, pos);
    }

    @Override
    public boolean isFluidValid(IBlockState state, World world, BlockPos pos, Fluid fluid) {
        return FluidloggedUtils.isCompatibleFluid(parentFluid, fluid);
    }

    @Override
    public boolean isFluidloggable(IBlockState state, IBlockAccess world, BlockPos pos, FluidState fluidState) {
        World real = FluidloggedBridge1122.world(world);
        return fluidState.isEmpty() ? isFluidloggable(state, real, pos)
                : isFluidValid(state, real, pos, fluidState.getFluid()) && (fluidState.isSource()
                        || fluidState.getActualHeight(world, pos) >= 1.0F && real != null && FluidloggedUtils.canCreateSource(fluidState.getState(), real, pos));
    }

    @Override
    public EnumActionResult onFluidFill(World world, BlockPos pos, IBlockState here, FluidState newFluid, int blockFlags) {
        if (!newFluid.isSource()) {
            if (newFluid.getActualHeight(world, pos) < 1.0F) {
                world.playEvent(2001, pos, getStateId(here));
                dropBlockAsItem(world, pos, here, 0);
                world.setBlockState(pos, newFluid.getState(), blockFlags);
                return EnumActionResult.SUCCESS;
            }
            if (FluidloggedUtils.canCreateSource(newFluid.getState(), world, pos) && FluidloggedUtils.setFluidState(world, pos, here, newFluid.toSource(), false)) {
                return EnumActionResult.SUCCESS;
            }
        }
        return EnumActionResult.PASS;
    }

    @Override
    public EnumActionResult onFluidDrain(World world, BlockPos pos, IBlockState here, int blockFlags) {
        world.playEvent(2001, pos, getStateId(here));
        dropBlockAsItem(world, pos, here, 0);
        world.setBlockState(pos, dev.modding.legacyconnector.v1_12_2.bridge.Vanilla1122.airState(), blockFlags);
        return EnumActionResult.SUCCESS;
    }

    @Override
    public boolean overrideApplyDefaultsSetting() {
        return true;
    }
}
