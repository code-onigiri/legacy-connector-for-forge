package legacyconnector.v1_7_10.net.minecraft.tileentity;

import dev.modding.legacyconnector.v1_7_10.bridge.VanillaInventoryTile;
import dev.modding.legacyconnector.v1_7_10.bridge.VanillaOps;

/** View of a vanilla brewing stand: its slots through the inventory view (sided like the modern stand), plus the brew time. */
public class TileEntityBrewingStand extends VanillaInventoryTile implements legacyconnector.v1_7_10.net.minecraft.inventory.ISidedInventory {
    private final net.minecraft.world.level.block.entity.BrewingStandBlockEntity mcc$stand;

    /** Own brew time when this is a mod's subclass (no vanilla stand behind it). */
    private int mcc$ownBrewTime;

    /** A mod's subclass (custom brewing stands): four slots of its own, no vanilla block entity behind it. */
    public TileEntityBrewingStand() {
        super(new net.minecraft.world.SimpleContainer(4));
        this.mcc$stand = null;
    }

    public TileEntityBrewingStand(net.minecraft.world.level.block.entity.BrewingStandBlockEntity stand) {
        super(stand);
        this.mcc$stand = stand;
    }

    /** Ticks left of the brew (400 at the start, 0 when idle). */
    public int getBrewTime() {
        if (mcc$stand == null) return mcc$ownBrewTime;
        return VanillaOps.getInt(mcc$stand, net.minecraft.world.level.block.entity.BrewingStandBlockEntity.class, "brewTime", 0);
    }

    public void func_145938_d(int ticks) {
        if (mcc$stand == null) {
            mcc$ownBrewTime = ticks;
            return;
        }
        VanillaOps.setInt(mcc$stand, net.minecraft.world.level.block.entity.BrewingStandBlockEntity.class, "brewTime", ticks);
    }

    /** The potion value after the ingredient in {@code stack} is added to {@code meta}: unchanged when the item is no ingredient. */
    public int func_145936_c(int meta, legacyconnector.v1_7_10.net.minecraft.item.ItemStack stack) {
        if (stack == null) return meta;
        return stack.getItem().isPotionIngredient(stack) ? legacyconnector.v1_7_10.net.minecraft.potion.PotionHelper.applyIngredient(meta, stack.getItem().getPotionEffect(stack)) : meta;
    }

    /** MCP name of {@link #getBrewTime}. */
    public int func_145935_i() {
        return getBrewTime();
    }

    @Override
    public String getInventoryName() {
        return "container.brewing";
    }

    /** 1.7.10's rule for a mod's subclass: an ingredient in slot 3, potions and glass bottles in the others; the modern stand answers its own. */
    @Override
    public boolean isItemValidForSlot(int slot, legacyconnector.v1_7_10.net.minecraft.item.ItemStack stack) {
        if (mcc$stand != null) return super.isItemValidForSlot(slot, stack);
        if (stack == null || stack.getItem() == null) return false;
        if (slot == 3) return stack.getItem().isPotionIngredient(stack);
        return stack.getItem() instanceof legacyconnector.v1_7_10.net.minecraft.item.ItemPotion
                || stack.getItem() == legacyconnector.v1_7_10.net.minecraft.init.Items.glass_bottle;
    }

    /** 1.7.10's faces for a mod's subclass: the top reaches the ingredient, every other side the three bottles; the modern stand answers its own. */
    @Override
    public int[] getAccessibleSlotsFromSide(int side) {
        if (mcc$stand != null) return dev.modding.legacyconnector.v1_7_10.bridge.VanillaSidedInventoryTile.slots(mcc$stand, side);
        return side == 1 ? new int[] {3} : new int[] {0, 1, 2};
    }

    @Override
    public boolean canInsertItem(int slot, legacyconnector.v1_7_10.net.minecraft.item.ItemStack stack, int side) {
        if (mcc$stand != null) return dev.modding.legacyconnector.v1_7_10.bridge.VanillaSidedInventoryTile.insert(mcc$stand, slot, stack, side);
        return isItemValidForSlot(slot, stack);
    }

    @Override
    public boolean canExtractItem(int slot, legacyconnector.v1_7_10.net.minecraft.item.ItemStack stack, int side) {
        if (mcc$stand != null) return dev.modding.legacyconnector.v1_7_10.bridge.VanillaSidedInventoryTile.extract(mcc$stand, slot, stack, side);
        return true;
    }
}
