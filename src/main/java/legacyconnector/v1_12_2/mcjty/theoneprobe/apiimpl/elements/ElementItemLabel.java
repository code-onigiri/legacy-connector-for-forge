package legacyconnector.v1_12_2.mcjty.theoneprobe.apiimpl.elements;

import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;

public class ElementItemLabel extends BaseElement {
    private final ItemStack stack;

    public ElementItemLabel(ItemStack stack) {
        this.stack = stack;
    }

    public ItemStack getStack() {
        return stack;
    }

    @Override
    public int getID() {
        return 2;
    }
}
