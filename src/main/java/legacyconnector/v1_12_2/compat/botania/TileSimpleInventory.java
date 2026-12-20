package legacyconnector.v1_12_2.compat.botania;

import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound;
import legacyconnector.v1_12_2.net.minecraft.util.EnumFacing;
import legacyconnector.v1_12_2.net.minecraftforge.common.capabilities.Capability;
import legacyconnector.v1_12_2.net.minecraftforge.items.CapabilityItemHandler;
import legacyconnector.v1_12_2.net.minecraftforge.items.IItemHandlerModifiable;
import legacyconnector.v1_12_2.net.minecraftforge.items.ItemStackHandler;

/** 1.12.2's base of tile entities with items, for add-ons' own ones. */
public abstract class TileSimpleInventory extends TileMod {
    protected SimpleItemStackHandler itemHandler = createItemHandler();

    @Override
    public void readPacketNBT(NBTTagCompound tag) {
        itemHandler = createItemHandler();
        itemHandler.deserializeNBT(tag);
    }

    @Override
    public void writePacketNBT(NBTTagCompound tag) {
        tag.merge(itemHandler.serializeNBT());
    }

    public abstract int getSizeInventory();

    protected SimpleItemStackHandler createItemHandler() {
        return new SimpleItemStackHandler(this, true);
    }

    public IItemHandlerModifiable getItemHandler() {
        return itemHandler;
    }

    @Override
    public boolean hasCapability(Capability<?> capability, EnumFacing facing) {
        return capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY || super.hasCapability(capability, facing);
    }

    @Override
    @SuppressWarnings("unchecked")
    public <T> T getCapability(Capability<T> capability, EnumFacing facing) {
        return capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY ? (T) itemHandler : super.getCapability(capability, facing);
    }

    public static class SimpleItemStackHandler extends ItemStackHandler {
        private final boolean allowWrite;
        private final TileSimpleInventory tile;

        public SimpleItemStackHandler(TileSimpleInventory tile, boolean allowWrite) {
            super(tile.getSizeInventory());
            this.allowWrite = allowWrite;
            this.tile = tile;
        }

        @Override
        public ItemStack insertItem(int slot, ItemStack stack, boolean simulate) {
            return allowWrite ? super.insertItem(slot, stack, simulate) : stack;
        }

        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return allowWrite ? super.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
        }

        @Override
        public void onContentsChanged(int slot) {
            tile.markDirty();
        }
    }
}
