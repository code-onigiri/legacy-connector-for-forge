package legacyconnector.v1_12_2.net.minecraft.inventory;

import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraft.util.NonNullList;

/** Watches a container (the player who has it open is one: {@code EntityPlayerMP}). */
public interface IContainerListener {
    void sendAllContents(Container container, NonNullList<ItemStack> items);

    /** 1.8 to 1.10's form, with a plain list. */
    default void sendAllContents(Container container, java.util.List<ItemStack> items) {
        NonNullList<ItemStack> all = NonNullList.create();
        for (ItemStack stack : items) all.add(stack == null ? ItemStack.EMPTY : stack);
        sendAllContents(container, all);
    }

    void sendSlotContents(Container container, int slot, ItemStack stack);

    /** A progress bar value (furnace burn time, machine energy): arrives in the client container's {@code updateProgressBar}. */
    void sendWindowProperty(Container container, int id, int value);

    void sendAllWindowProperties(Container container, IInventory inventory);
}
