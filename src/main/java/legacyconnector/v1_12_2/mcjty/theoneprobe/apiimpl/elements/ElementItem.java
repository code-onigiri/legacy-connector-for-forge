package legacyconnector.v1_12_2.mcjty.theoneprobe.apiimpl.elements;

import legacyconnector.v1_12_2.mcjty.theoneprobe.api.IItemStyle;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;

public class ElementItem extends BaseElement {
    private final ItemStack stack;
    private final IItemStyle style;

    public ElementItem(ItemStack stack, IItemStyle style) {
        this.stack = stack;
        this.style = style;
    }

    public ItemStack getStack() {
        return stack;
    }

    public IItemStyle getStyle() {
        return style;
    }

    @Override
    public int getID() {
        return 0;
    }
}
