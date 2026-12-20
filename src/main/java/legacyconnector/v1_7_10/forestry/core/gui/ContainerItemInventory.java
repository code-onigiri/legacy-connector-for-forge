// Forestry 4.x internal class that add-ons (Magic Bees) extend or call; re-implemented for the Forestry bridge (compat/forestry).
package legacyconnector.v1_7_10.forestry.core.gui;

import legacyconnector.v1_7_10.forestry.core.inventory.ItemInventory;
import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_7_10.net.minecraft.entity.player.InventoryPlayer;
import legacyconnector.v1_7_10.net.minecraft.inventory.Container;
import legacyconnector.v1_7_10.net.minecraft.inventory.Slot;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;

/** Forestry 4's container of an item inventory: the player's inventory at (xInv, yInv), the held parent item locked in place. */
public abstract class ContainerItemInventory<I extends ItemInventory> extends Container {
    protected final I inventory;

    protected ContainerItemInventory(I inventory, InventoryPlayer playerInventory, int xInv, int yInv) {
        this.inventory = inventory;
        for (int row = 0; row < 3; row++) {
            for (int col = 0; col < 9; col++) addNormalSlot(playerInventory, col + row * 9 + 9, xInv + col * 18, yInv + row * 18);
        }
        for (int col = 0; col < 9; col++) addHotbarSlot(playerInventory, col, xInv + col * 18, yInv + 58);
    }

    protected void addNormalSlot(InventoryPlayer playerInventory, int slot, int x, int y) {
        addSlotToContainer(new Slot(playerInventory, slot, x, y));
    }

    protected void addHotbarSlot(InventoryPlayer playerInventory, int slot, int x, int y) {
        addSlotToContainer(new Slot(playerInventory, slot, x, y) {
            @Override
            public boolean canTakeStack(EntityPlayer player) {
                // the open item must not be moved out of its slot while its inventory is open
                return !ContainerItemInventory.this.inventory.isParentItemInventory(getStack());
            }
        });
    }

    protected final boolean canAccess(EntityPlayer player) {
        return player != null && inventory.isUseableByPlayer(player);
    }

    @Override
    public final boolean canInteractWith(EntityPlayer player) {
        return canAccess(player);
    }

    @Override
    public ItemStack slotClick(int slotId, int button, int mode, EntityPlayer player) {
        if (slotId >= 0 && slotId < inventorySlots.size()) {
            Slot slot = (Slot) inventorySlots.get(slotId);
            if (slot != null && inventory.isParentItemInventory(slot.getStack())) return null;
        }
        ItemStack out = super.slotClick(slotId, button, mode, player);
        inventory.onSlotClick(player);
        return out;
    }
}
