package legacyconnector.v1_12_2.net.minecraft.tileentity;

import legacyconnector.v1_12_2.net.minecraft.item.Item;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;

/** 1.12.2's flower pot tile entity: the item planted and its metadata (mods' pots extend it). */
public class TileEntityFlowerPot extends TileEntity implements dev.modding.legacyconnector.v1_12_2.bridge.TileViews1122.Refreshable {
    private Item flowerPotItem;
    private int flowerPotData;

    public TileEntityFlowerPot() {
    }

    public TileEntityFlowerPot(Item potItem, int potData) {
        this.flowerPotItem = potItem;
        this.flowerPotData = potData;
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound compound) {
        super.writeToNBT(compound);
        ResourceLocation name = flowerPotItem == null ? null : Item.REGISTRY.getNameForObject(flowerPotItem);
        compound.setString("Item", name == null ? "" : name.toString());
        compound.setInteger("Data", flowerPotData);
        return compound;
    }

    @Override
    public void readFromNBT(NBTTagCompound compound) {
        super.readFromNBT(compound);
        if (compound.hasKey("Item", 8)) flowerPotItem = Item.getByNameOrId(compound.getString("Item"));
        else flowerPotItem = Item.getItemById(compound.getInteger("Item"));
        flowerPotData = compound.getInteger("Data");
    }

    @Override
    public NBTTagCompound getUpdateTag() {
        return writeToNBT(new NBTTagCompound());
    }

    /** A view of a game flower pot (the plant is the pot block itself: potted_poppy): the plant is read from there. */
    @Override
    public void mcc$refresh() {
        // through the accessor: during generation that is the generation region (a worker must never read the real level)
        var level = world == null ? null : world.mcc$access();
        if (level == null || pos == null) return;
        var block = level.getBlockState(new net.minecraft.core.BlockPos(pos.getX(), pos.getY(), pos.getZ())).getBlock();
        if (!(block instanceof net.minecraft.world.level.block.FlowerPotBlock pot)) return;
        var plant = pot.getContent();
        if (plant == null || plant == net.minecraft.world.level.block.Blocks.AIR) {
            flowerPotItem = null;
            flowerPotData = 0;
            return;
        }
        ItemStack legacy = dev.modding.legacyconnector.v1_12_2.bridge.Stacks1122.fromModern(new net.minecraft.world.item.ItemStack(plant));
        flowerPotItem = legacy.isEmpty() ? null : legacy.getItem();
        flowerPotData = legacy.isEmpty() ? 0 : legacy.getMetadata();
    }

    public void setItemStack(ItemStack stack) {
        flowerPotItem = stack == null || stack.isEmpty() ? null : stack.getItem();
        flowerPotData = stack == null || stack.isEmpty() ? 0 : stack.getMetadata();
    }

    public ItemStack getFlowerItemStack() {
        return flowerPotItem == null ? ItemStack.EMPTY : new ItemStack(flowerPotItem, 1, flowerPotData);
    }

    public Item getFlowerPotItem() {
        return flowerPotItem;
    }

    public int getFlowerPotData() {
        return flowerPotData;
    }

    /** 1.8: the plant as an item and its damage. */
    public void setFlowerPotData(Item item, int data) {
        setItemStack(item == null ? ItemStack.EMPTY : new ItemStack(item, 1, data));
    }
}
