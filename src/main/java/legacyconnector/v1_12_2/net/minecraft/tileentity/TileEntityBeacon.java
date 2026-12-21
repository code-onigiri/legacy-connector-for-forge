package legacyconnector.v1_12_2.net.minecraft.tileentity;

import legacyconnector.v1_12_2.net.minecraft.init.MobEffects;
import legacyconnector.v1_12_2.net.minecraft.potion.Potion;

/**
 * 1.12.2's beacon: the effects it can give per pyramid level and the pyramid level it has. A beacon of the game is seen through a view
 * reading the modern beacon's level.
 */
public class TileEntityBeacon extends TileEntity implements dev.modding.legacyconnector.v1_12_2.bridge.TileViews1122.Refreshable,
        legacyconnector.v1_12_2.net.minecraft.inventory.IInventory {
    public static final Potion[][] EFFECTS_LIST = new Potion[][] {{MobEffects.SPEED, MobEffects.HASTE}, {MobEffects.RESISTANCE, MobEffects.JUMP_BOOST},
            {MobEffects.STRENGTH}, {MobEffects.REGENERATION}};
    /** Every effect a beacon may give (1.12's validation set). */
    private static final java.util.Set<Potion> VALID_EFFECTS = mcc$validEffects();

    private static java.util.Set<Potion> mcc$validEffects() {
        java.util.Set<Potion> out = new java.util.HashSet<>();
        for (Potion[] tier : EFFECTS_LIST) for (Potion p : tier) if (p != null) out.add(p);
        return out;
    }

    private int levels = -1;
    private final net.minecraft.world.level.block.entity.BeaconBlockEntity mcc$beacon;

    public TileEntityBeacon() {
        this.mcc$beacon = null;
    }

    /** A view of a game beacon. */
    public TileEntityBeacon(net.minecraft.world.level.block.entity.BeaconBlockEntity beacon) {
        this.mcc$beacon = beacon;
        mcc$refresh();
    }

    @Override
    public void mcc$refresh() {
        if (mcc$beacon == null) return;
        try {
            var f = dev.modding.legacyconnector.core.util.SrgReflect.field(net.minecraft.world.level.block.entity.BeaconBlockEntity.class, "levels");
            f.setAccessible(true);
            levels = f.getInt(mcc$beacon);
        } catch (ReflectiveOperationException | RuntimeException e) {
            // keep the last level
        }
    }

    /** The pyramid level (0-4; -1 before the first check). */
    public int getLevels() {
        return levels;
    }

    /** The IInventory-style fields of the beacon screen: 0 the pyramid level, 1 the primary and 2 the secondary effect id (0 when none). */
    public int getField(int id) {
        if (id == 0) return levels;
        if (id != 1 && id != 2 || mcc$beacon == null) return 0;
        try {
            var f = dev.modding.legacyconnector.core.util.SrgReflect.field(net.minecraft.world.level.block.entity.BeaconBlockEntity.class, id == 1 ? "primaryPower" : "secondaryPower");
            f.setAccessible(true);
            var holder = (net.minecraft.core.Holder<?>) f.get(mcc$beacon);
            if (holder == null || !(holder.value() instanceof net.minecraft.world.effect.MobEffect effect)) return 0;
            var key = net.minecraft.core.registries.BuiltInRegistries.MOB_EFFECT.getKey(effect);
            Potion potion = key == null ? null : Potion.getPotionFromResourceLocation(key.toString());
            return potion == null ? 0 : Potion.getIdFromPotion(potion);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return 0;
        }
    }

    // ------------------------------------------------------------------ IInventory: the payment slot of 1.12.2's beacon
    // (the modern beacon keeps its payment in the open menu only, so a view's slot is its own and starts empty)

    private legacyconnector.v1_12_2.net.minecraft.item.ItemStack payment = legacyconnector.v1_12_2.net.minecraft.item.ItemStack.EMPTY;
    private String customName;

    @Override public int getSizeInventory() { return 1; }
    @Override public boolean isEmpty() { return payment.isEmpty(); }
    @Override public legacyconnector.v1_12_2.net.minecraft.item.ItemStack getStackInSlot(int index) {
        return index == 0 ? payment : legacyconnector.v1_12_2.net.minecraft.item.ItemStack.EMPTY;
    }
    @Override public legacyconnector.v1_12_2.net.minecraft.item.ItemStack decrStackSize(int index, int count) {
        if (index != 0 || payment.isEmpty() || count <= 0) return legacyconnector.v1_12_2.net.minecraft.item.ItemStack.EMPTY;
        if (count >= payment.getCount()) {
            var out = payment;
            payment = legacyconnector.v1_12_2.net.minecraft.item.ItemStack.EMPTY;
            return out;
        }
        return payment.splitStack(count);
    }
    @Override public legacyconnector.v1_12_2.net.minecraft.item.ItemStack removeStackFromSlot(int index) {
        if (index != 0) return legacyconnector.v1_12_2.net.minecraft.item.ItemStack.EMPTY;
        var out = payment;
        payment = legacyconnector.v1_12_2.net.minecraft.item.ItemStack.EMPTY;
        return out;
    }
    @Override public void setInventorySlotContents(int index, legacyconnector.v1_12_2.net.minecraft.item.ItemStack stack) {
        if (index == 0) payment = stack == null ? legacyconnector.v1_12_2.net.minecraft.item.ItemStack.EMPTY : stack;
    }
    @Override public int getInventoryStackLimit() { return 1; }
    @Override public boolean isUsableByPlayer(legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer player) {
        if (world == null || world.getTileEntity(pos) != this) return false;
        return player != null && player.getDistanceSq(pos.getX() + 0.5D, pos.getY() + 0.5D, pos.getZ() + 0.5D) <= 64.0D;
    }
    @Override public void openInventory(legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer player) {}
    @Override public void closeInventory(legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer player) {}
    @Override public boolean isItemValidForSlot(int index, legacyconnector.v1_12_2.net.minecraft.item.ItemStack stack) {
        return index == 0 && stack != null && !stack.isEmpty() && stack.getItem().isBeaconPayment(stack);
    }
    @Override public void setField(int id, int value) {
        if (id == 0) levels = value;
    }
    @Override public int getFieldCount() { return 3; }
    @Override public void clear() { payment = legacyconnector.v1_12_2.net.minecraft.item.ItemStack.EMPTY; }
    @Override public String getName() { return hasCustomName() ? customName : "container.beacon"; }
    @Override public boolean hasCustomName() { return customName != null && !customName.isEmpty(); }
    public void setName(String name) { customName = name; }

    /** The coloured parts of the beam (a mod's beacon fills them in its update; a view reads the modern beacon's). */
    private final java.util.List<BeamSegment> beamSegments = new java.util.ArrayList<>();
    /** Whether the beam reaches the sky (a full pyramid is not needed). */
    private boolean isComplete;

    /** 1.12 recomputed the beam's coloured parts here; the modern beacon keeps them, so this refreshes the view of them. */
    private void updateSegmentColors() {
        getBeamSegments();
    }

    public java.util.List<BeamSegment> getBeamSegments() {
        if (mcc$beacon != null) {
            beamSegments.clear();
            for (var section : mcc$beacon.getBeamSections()) {
                float[] cf = section.getColor(); int c = ((int)(cf[0]*255)<<16)|((int)(cf[1]*255)<<8)|(int)(cf[2]*255);
                BeamSegment segment = new BeamSegment(new float[] {(c >> 16 & 255) / 255.0F, (c >> 8 & 255) / 255.0F, (c & 255) / 255.0F});
                segment.height = section.getHeight();
                beamSegments.add(segment);
            }
        }
        return beamSegments;
    }

    /** How strongly the beam is drawn: fully while it reaches the sky, not at all otherwise. */
    public float shouldBeamRender() {
        if (mcc$beacon != null) return mcc$beacon.getBeamSections().isEmpty() ? 0.0F : 1.0F;
        return isComplete ? 1.0F : 0.0F;
    }

    /** A vertical part of the beam with one colour. */
    public static class BeamSegment {
        private final float[] colors;
        private int height;

        public BeamSegment(float[] colorsIn) {
            this.colors = colorsIn;
            this.height = 1;
        }

        protected void incrementHeight() {
            ++this.height;
        }

        public float[] getColors() {
            return colors;
        }

        public int getHeight() {
            return height;
        }
    }
}
