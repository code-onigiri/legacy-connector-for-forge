package legacyconnector.v1_7_10.net.minecraft.tileentity;

import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_7_10.net.minecraft.inventory.IInventory;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound;
import legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagList;

/**
 * Legacy view of a vanilla chest. {@link #chestContents} must stay the first declared field: mods read it by index
 * through {@code ObfuscationReflectionHelper}. It is a snapshot refreshed whenever the view is fetched, and written
 * back into the real chest before the block at this position changes (so code that nulls entries and then
 * breaks the chest does not duplicate items).
 */
public class TileEntityChest extends TileEntity implements IInventory {
    private ItemStack[] chestContents = new ItemStack[27];
    public boolean adjacentChestChecked;
    public TileEntityChest adjacentChestZNeg;
    public TileEntityChest adjacentChestXPos;
    public TileEntityChest adjacentChestXNeg;
    public TileEntityChest adjacentChestZPos;
    public float lidAngle;
    public float prevLidAngle;
    public int numPlayersUsing;
    private final net.minecraft.world.Container mcc$inv;
    /** Set while a chunk's load event is posted: the chunk cannot be fetched yet. */
    public static final ThreadLocal<Boolean> MCC_CHUNK_LOADING = ThreadLocal.withInitial(() -> Boolean.FALSE);

    public TileEntityChest() {
        this.mcc$inv = null;
    }

    /** The chest type given at construction (0 normal, 1 trapped); -1 reads it from the block. */
    private int field_145982_r = -1;

    /** A chest of a fixed type (1.7.10 {@code TileEntityChest(int)}: 0 normal, 1 trapped), as the trapped chest block makes it. */
    public TileEntityChest(int type) {
        this();
        this.field_145982_r = type;
    }

    public TileEntityChest(net.minecraft.world.Container modern) {
        this.mcc$inv = modern;
        this.chestContents = new ItemStack[modern.getContainerSize()];
        mcc$refresh();
    }

    /** The modern container this chest views, or null for a chest made by legacy code. */
    public net.minecraft.world.Container mcc$container() {
        return mcc$inv;
    }

    public void mcc$refresh() {
        if (mcc$inv == null) return;
        if (mcc$inv instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest) {
            prevLidAngle = chest.getOpenNess(0.0F);
            lidAngle = chest.getOpenNess(1.0F);
        }
        if (mcc$inv instanceof net.minecraft.world.Nameable named) {
            var name = named.getCustomName();
            mcc$customName = name == null ? null : name.getString();
        }
        // Reading a chest with a pending loot table fills it and calls setChanged, which fetches the chunk and blocks the
        // server thread when the chunk is still being generated or loaded: keep the old snapshot until the chunk is ready.
        if (mcc$inv instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity r) {
            boolean hasLoot = false;
            try {
                var f = dev.modding.legacyconnector.core.util.SrgReflect.field(net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity.class, "lootTable");
                f.setAccessible(true);
                hasLoot = f.get(r) != null;
            } catch (ReflectiveOperationException ignored) {
            }
            if (hasLoot) {
                var level = r.getLevel();
                if (level == null || MCC_CHUNK_LOADING.get()) return;
                if (!level.isClientSide && level.getChunkSource().getChunkNow(r.getBlockPos().getX() >> 4, r.getBlockPos().getZ() >> 4) == null) return;
            }
        }
        if (chestContents.length != mcc$inv.getContainerSize()) chestContents = new ItemStack[mcc$inv.getContainerSize()];
        for (int i = 0; i < chestContents.length; i++) chestContents[i] = ItemStack.mcc$wrap(mcc$inv.getItem(i));
    }

    /** Writes array edits made through reflection back into the real chest. */
    public void mcc$flush() {
        if (mcc$inv == null) return;
        for (int i = 0; i < chestContents.length && i < mcc$inv.getContainerSize(); i++) {
            net.minecraft.world.item.ItemStack want = ItemStack.mcc$toModern(chestContents[i]);
            if (mcc$inv.getItem(i) != want) mcc$inv.setItem(i, want);
        }
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        var items = tag.getTagList("Items", 10);
        java.util.Arrays.fill(chestContents, null);
        for (int i = 0; i < items.tagCount(); i++) {
            var item = items.getCompoundTagAt(i);
            int slot = item.getByte("Slot") & 255;
            if (slot < chestContents.length) chestContents[slot] = ItemStack.loadItemStackFromNBT(item);
        }
        setCustomName(tag.getString("CustomName"));
        mcc$flush();
    }

    @Override
    public void writeToNBT(NBTTagCompound tag) {
        super.writeToNBT(tag);
        NBTTagList items = new NBTTagList();
        for (int i = 0; i < chestContents.length; i++) {
            ItemStack stack = chestContents[i];
            if (stack == null) continue;
            NBTTagCompound item = new NBTTagCompound();
            item.setByte("Slot", (byte) i);
            stack.writeToNBT(item);
            items.appendTag(item);
        }
        tag.setTag("Items", items);
        if (mcc$customName != null) tag.setString("CustomName", mcc$customName);
    }

    public void checkForAdjacentChests() {
    }

    @Override
    public void updateContainingBlockInfo() {
        super.updateContainingBlockInfo();
        adjacentChestChecked = false;
    }

    /** The chest type: 0 for a normal chest, 1 for a trapped chest (1.7.10 read it from the block). */
    public int getChestType() {
        if (field_145982_r >= 0) return field_145982_r;
        return getBlockType() == legacyconnector.v1_7_10.net.minecraft.init.Blocks.trapped_chest ? 1 : 0;
    }

    public int func_145980_j() {
        return getChestType();
    }

    @Override
    public int getSizeInventory() {
        return chestContents.length;
    }

    @Override
    public ItemStack getStackInSlot(int slot) {
        mcc$refresh();
        return chestContents[slot];
    }

    @Override
    public ItemStack decrStackSize(int slot, int amount) {
        ItemStack out = mcc$inv == null ? null : ItemStack.mcc$wrap(mcc$inv.removeItem(slot, amount));
        mcc$refresh();
        return out;
    }

    @Override
    public ItemStack getStackInSlotOnClosing(int slot) {
        ItemStack out = mcc$inv == null ? null : ItemStack.mcc$wrap(mcc$inv.removeItemNoUpdate(slot));
        mcc$refresh();
        return out;
    }

    @Override
    public void setInventorySlotContents(int slot, ItemStack stack) {
        if (mcc$inv != null) mcc$inv.setItem(slot, ItemStack.mcc$toModern(stack));
        else chestContents[slot] = stack;
        mcc$refresh();
    }

    @Override
    public String getInventoryName() {
        return mcc$customName != null ? mcc$customName : "container.chest";
    }

    @Override
    public boolean hasCustomInventoryName() {
        return mcc$customName != null;
    }

    private String mcc$customName;

    /** 1.6.4 {@code setChestGuiName}/{@code setCustomName}: the title shown by the chest's GUI. */
    public void setCustomName(String name) {
        this.mcc$customName = name == null || name.isEmpty() ? null : name;
        if (mcc$inv instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest) {
            chest.setCustomName(mcc$customName == null ? null : net.minecraft.network.chat.Component.literal(mcc$customName));
        }
    }

    public void func_145976_a(String name) {
        setCustomName(name);
    }

    @Override
    public int getInventoryStackLimit() {
        return 64;
    }

    @Override
    public boolean isUseableByPlayer(EntityPlayer player) {
        return true;
    }

    @Override
    public void openInventory() {
    }

    @Override
    public void closeInventory() {
    }

    @Override
    public boolean isItemValidForSlot(int slot, ItemStack stack) {
        return true;
    }
}
