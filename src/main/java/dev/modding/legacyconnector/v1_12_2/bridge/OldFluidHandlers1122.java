package dev.modding.legacyconnector.v1_12_2.bridge;

import legacyconnector.v1_12_2.net.minecraft.util.EnumFacing;
import legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidStack;
import legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidTankInfo;
import legacyconnector.v1_12_2.net.minecraftforge.fluids.capability.FluidTankProperties;
import legacyconnector.v1_12_2.net.minecraftforge.fluids.capability.IFluidHandler;
import legacyconnector.v1_12_2.net.minecraftforge.fluids.capability.IFluidTankProperties;

/**
 * A tile entity of Minecraft 1.8 to 1.10 implements {@code net.minecraftforge.fluids.IFluidHandler} (every call names a side); the modern fluid handler capability
 * the rest of the layer reads is the side-less {@code capability.IFluidHandler}. This view answers the capability for one side of such a tile.
 */
public final class OldFluidHandlers1122 implements IFluidHandler {
    private final legacyconnector.v1_12_2.net.minecraftforge.fluids.IFluidHandler old;
    private final EnumFacing side;

    private OldFluidHandlers1122(legacyconnector.v1_12_2.net.minecraftforge.fluids.IFluidHandler old, EnumFacing side) {
        this.old = old;
        this.side = side;
    }

    /** @return the capability view of {@code tile} for {@code side}, or null when the tile does not implement the old interface */
    public static IFluidHandler of(Object tile, EnumFacing side) {
        return tile instanceof legacyconnector.v1_12_2.net.minecraftforge.fluids.IFluidHandler h ? new OldFluidHandlers1122(h, side) : null;
    }

    @Override
    public IFluidTankProperties[] getTankProperties() {
        FluidTankInfo[] info = old.getTankInfo(side);
        if (info == null) return new IFluidTankProperties[0];
        IFluidTankProperties[] out = new IFluidTankProperties[info.length];
        for (int i = 0; i < info.length; i++) {
            FluidStack contents = info[i] == null ? null : info[i].fluid;
            int capacity = info[i] == null ? 0 : info[i].capacity;
            boolean fill = contents == null ? old.canFill(side, null) : old.canFill(side, contents.getFluid());
            boolean drain = contents != null && old.canDrain(side, contents.getFluid());
            out[i] = new FluidTankProperties(contents, capacity, fill, drain);
        }
        return out;
    }

    @Override
    public int fill(FluidStack resource, boolean doFill) {
        return resource == null || !old.canFill(side, resource.getFluid()) ? 0 : old.fill(side, resource, doFill);
    }

    @Override
    public FluidStack drain(FluidStack resource, boolean doDrain) {
        return resource == null || !old.canDrain(side, resource.getFluid()) ? null : old.drain(side, resource, doDrain);
    }

    @Override
    public FluidStack drain(int maxDrain, boolean doDrain) {
        return old.drain(side, maxDrain, doDrain);
    }
}
