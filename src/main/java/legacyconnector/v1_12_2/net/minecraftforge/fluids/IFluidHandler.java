package legacyconnector.v1_12_2.net.minecraftforge.fluids;

import legacyconnector.v1_12_2.net.minecraft.util.EnumFacing;

/**
 * The fluid handler interface of Forge 1.8 to 1.10 (before capabilities took over in 1.11): every method names the side. A tile entity that implements it
 * is offered to the modern fluid handler capability through {@code TileEntity.getCapability} (see {@code OldFluidHandlers1122}).
 */
public interface IFluidHandler {
    int fill(EnumFacing from, FluidStack resource, boolean doFill);

    FluidStack drain(EnumFacing from, FluidStack resource, boolean doDrain);

    FluidStack drain(EnumFacing from, int maxDrain, boolean doDrain);

    boolean canFill(EnumFacing from, Fluid fluid);

    boolean canDrain(EnumFacing from, Fluid fluid);

    FluidTankInfo[] getTankInfo(EnumFacing from);
}
