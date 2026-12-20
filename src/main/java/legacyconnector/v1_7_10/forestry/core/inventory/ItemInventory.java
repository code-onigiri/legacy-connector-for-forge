// Forestry 4.x internal class that add-ons (Magic Bees) extend or call; re-implemented for the Forestry bridge (compat/forestry).
package legacyconnector.v1_7_10.forestry.core.inventory;

import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_7_10.net.minecraft.inventory.IInventory;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound;

/**
 * Forestry 4's inventory of an item (backpack-like): the slots live in the parent stack's NBT under "Items" (one compound per slot,
 * key "Slot" + index), as Forestry 4 stored them, so stacks made by the original mod keep their contents.
 */
public abstract class ItemInventory implements IInventory {
    private static final String KEY_ITEMS = "Items";
    private static final String KEY_SLOTS = "Slot";
    private final EntityPlayer player;
    private final ItemStack parent;
    private final ItemStack[] inventoryStacks;

    public ItemInventory(EntityPlayer player, int size, ItemStack parent) {
        this.player = player;
        this.parent = parent;
        this.inventoryStacks = new ItemStack[size];
        NBTTagCompound tag = parent == null ? null : parent.getTagCompound();
        if (parent != null && tag == null) {
            tag = new NBTTagCompound();
            parent.setTagCompound(tag);
        }
        if (tag != null) readFromNBT(tag);
    }

    public static int getOccupiedSlotCount(ItemStack stack) {
        NBTTagCompound tag = stack == null ? null : stack.getTagCompound();
        if (tag == null || !tag.hasKey(KEY_ITEMS)) return 0;
        return tag.getCompoundTag(KEY_ITEMS).getKeySet().size();
    }

    public EntityPlayer getPlayer() {
        return player;
    }

    public boolean isParentItemInventory(ItemStack stack) {
        return stack != null && parent != null && stack.getItem() == parent.getItem()
                && java.util.Objects.equals(stack.getTagCompound(), parent.getTagCompound());
    }

    protected ItemStack getParent() {
        return parent;
    }

    public void readFromNBT(NBTTagCompound nbt) {
        if (nbt == null || !nbt.hasKey(KEY_ITEMS)) return;
        NBTTagCompound items = nbt.getCompoundTag(KEY_ITEMS);
        for (int i = 0; i < inventoryStacks.length; i++) {
            String key = KEY_SLOTS + i;
            inventoryStacks[i] = items.hasKey(key) ? ItemStack.loadItemStackFromNBT(items.getCompoundTag(key)) : null;
        }
    }

    private void writeToParentNBT() {
        if (parent == null) return;
        NBTTagCompound tag = parent.getTagCompound();
        if (tag == null) {
            tag = new NBTTagCompound();
            parent.setTagCompound(tag);
        }
        NBTTagCompound items = new NBTTagCompound();
        for (int i = 0; i < inventoryStacks.length; i++) {
            ItemStack s = inventoryStacks[i];
            if (s != null && ItemStack.mcc$get$stackSize(s) > 0) items.setTag(KEY_SLOTS + i, s.writeToNBT(new NBTTagCompound()));
        }
        tag.setTag(KEY_ITEMS, items);
    }

    public void onSlotClick(EntityPlayer player) {}

    @Override
    public ItemStack decrStackSize(int slot, int amount) {
        ItemStack s = inventoryStacks[slot];
        if (s == null) return null;
        ItemStack out;
        if (ItemStack.mcc$get$stackSize(s) <= amount) {
            out = s;
            inventoryStacks[slot] = null;
        } else {
            out = s.splitStack(amount);
            if (ItemStack.mcc$get$stackSize(s) <= 0) inventoryStacks[slot] = null;
        }
        markDirty();
        return out;
    }

    @Override
    public void setInventorySlotContents(int slot, ItemStack stack) {
        inventoryStacks[slot] = stack;
        if (stack != null && ItemStack.mcc$get$stackSize(stack) > getInventoryStackLimit()) ItemStack.mcc$set$stackSize(stack, getInventoryStackLimit());
        markDirty();
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        return slot >= 0 && slot < inventoryStacks.length ? inventoryStacks[slot] : null;
    }

    @Override
    public int getSizeInventory() {
        return inventoryStacks.length;
    }

    @Override
    public String getInventoryName() {
        return "BeeBag";
    }

    @Override
    public int getInventoryStackLimit() {
        return 64;
    }

    @Override
    public final void markDirty() {
        writeToParentNBT();
    }

    @Override
    public boolean isUseableByPlayer(EntityPlayer player) {
        return true;
    }

    @Override
    public boolean hasCustomInventoryName() {
        return true;
    }

    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        return canSlotAccept(slot, stack);
    }

    @Override
    public void openInventory() {}

    @Override
    public void closeInventory() {}

    @Override
    public ItemStack getStackInSlotOnClosing(int slot) {
        ItemStack s = getStackInSlot(slot);
        if (s != null) setInventorySlotContents(slot, null);
        return s;
    }

    public boolean canSlotAccept(int slot, ItemStack stack) {
        return true;
    }

    public boolean isLocked(int slot) {
        return false;
    }
}
