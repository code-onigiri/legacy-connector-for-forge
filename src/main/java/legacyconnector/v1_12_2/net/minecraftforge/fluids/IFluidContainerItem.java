package legacyconnector.v1_12_2.net.minecraftforge.fluids;

import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;

/** The fluid container item interface of Forge 1.8 to 1.10 (the stack is passed to every method). */
public interface IFluidContainerItem {
    FluidStack getFluid(ItemStack container);

    int getCapacity(ItemStack container);

    int fill(ItemStack container, FluidStack resource, boolean doFill);

    FluidStack drain(ItemStack container, int maxDrain, boolean doDrain);
}
