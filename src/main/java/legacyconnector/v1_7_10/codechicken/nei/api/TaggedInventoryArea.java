package legacyconnector.v1_7_10.codechicken.nei.api;

import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_7_10.net.minecraft.inventory.IInventory;
import legacyconnector.v1_7_10.net.minecraft.inventory.Slot;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;

/** A named inventory area of a GUI (NEI's fast-transfer targets). */
public class TaggedInventoryArea {
    public final String tagName;
    public final List<Slot> slots = new ArrayList<>();
    public final IInventory inventory;

    public TaggedInventoryArea(IInventory inv) {
        this("", inv);
    }

    public TaggedInventoryArea(String tag, IInventory inv) {
        this.tagName = tag;
        this.inventory = inv;
    }

    /** NEI 1.5.2-1.6.4: the player's own inventory, tagged "Player". */
    public TaggedInventoryArea(legacyconnector.v1_7_10.net.minecraft.entity.player.InventoryPlayer inv) {
        this("Player", inv);
    }

    /** NEI 1.5.2-1.6.4: the container's slots firstSlot..lastSlot (inclusive) under a tag. */
    public TaggedInventoryArea(String tag, int firstSlot, int lastSlot, legacyconnector.v1_7_10.net.minecraft.inventory.Container container) {
        this.tagName = tag;
        this.inventory = null;
        for (int i = Math.max(0, firstSlot); i <= lastSlot && i < container.inventorySlots.size(); i++) slots.add((Slot) container.inventorySlots.get(i));
    }

    public List<ItemStack> contents() {
        List<ItemStack> list = new ArrayList<>();
        if (inventory == null) {
            for (Slot slot : slots) list.add(slot.getStack());
            return list;
        }
        for (int i = 0; i < inventory.getSizeInventory(); i++) list.add(inventory.getStackInSlot(i));
        return list;
    }
}
