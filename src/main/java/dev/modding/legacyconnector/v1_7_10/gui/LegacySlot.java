package dev.modding.legacyconnector.v1_7_10.gui;

import legacyconnector.v1_7_10.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import dev.modding.legacyconnector.v1_7_10.bridge.EntityBridge;

/** Modern slot delegating every decision to a legacy slot (custom validation, stack limits, pickup hooks). */
public final class LegacySlot extends Slot {
    private final legacyconnector.v1_7_10.net.minecraft.inventory.Slot legacy;

    public LegacySlot(legacyconnector.v1_7_10.net.minecraft.inventory.Slot legacy) {
        super(LegacyInventoryContainer.of(legacy.inventory), legacy.getSlotIndex(), legacy.xDisplayPosition, legacy.yDisplayPosition);
        this.legacy = legacy;
    }

    public legacyconnector.v1_7_10.net.minecraft.inventory.Slot legacy() {
        return legacy;
    }

    boolean isAm2SpellBook() {
        return legacy.getClass().getName().equals("am2.containers.slots.SlotInscriptionTable")
                && getItem().is(net.minecraft.world.item.Items.WRITTEN_BOOK);
    }

    private static EntityPlayer player(Player p) {
        return (EntityPlayer) EntityBridge.wrap(p);
    }

    /** Marks a synced stack that stands for a legacy stack of size 0 (CUSTOM_DATA key; removed again on the receiving side). */
    static final String SIZE_ZERO_KEY = "legacyconnector:size0";
    private static final ThreadLocal<Boolean> SYNCING = new ThreadLocal<>();

    /** Runs a menu's slot syncing: meanwhile a slot holding a legacy stack of size 0 reports it as a marked stack of one (see {@link #getItem}). */
    static void syncing(Runnable sync) {
        Boolean before = SYNCING.get();
        SYNCING.set(Boolean.TRUE);
        try {
            sync.run();
        } finally {
            if (before == null) SYNCING.remove();
            else SYNCING.set(before);
        }
    }

    @Override
    public net.minecraft.world.item.ItemStack getItem() {
        try {
            ItemStack stack = legacy.getStack();
            net.minecraft.world.item.ItemStack modern = ItemStack.mcc$toModern(stack);
            if (modern.isEmpty() && stack != null && SYNCING.get() != null) return sizeZeroForSync(stack, modern);
            return modern;
        } catch (RuntimeException | LinkageError e) {
            // a slot whose inventory is smaller than the container assumed (client/server mismatch) shows as empty
            logOnce(e);
            return net.minecraft.world.item.ItemStack.EMPTY;
        }
    }

    private boolean logged;

    private void logOnce(Throwable e) {
        if (!logged) {
            logged = true;
            org.slf4j.LoggerFactory.getLogger("LegacyConnector/Gui").warn("Legacy slot {} of {} cannot be read: {}", legacy.slotNumber, legacy.getClass().getName(), e.toString());
        }
    }

    /**
     * 1.7.10 synced a slot's stack of size 0 with its item (Applied Energistics opens its crafting amount screen with the craftable
     * entry, a stack of size 0, in a slot; "Begin" sends that slot's stack as the request). A modern stack of size 0 is empty and synced
     * as nothing, so the client's slot was empty and the request carried no item (#359). The sync carries a stack of one with a marker.
     */
    private static net.minecraft.world.item.ItemStack sizeZeroForSync(ItemStack stack, net.minecraft.world.item.ItemStack modern) {
        if (ItemStack.mcc$get$stackSize(stack) != 0) return modern;
        net.minecraft.world.item.ItemStack shown = stack.mcc$displayStack();
        if (shown.isEmpty()) return modern;
        shown = shown.copy();
        shown.getOrCreateTag().putBoolean(SIZE_ZERO_KEY, true);
        return shown;
    }

    /** A synced stack that stands for a legacy stack of size 0 (see {@link #sizeZeroForSync}), as that stack; null for any other stack. */
    static ItemStack sizeZeroFromSync(net.minecraft.world.item.ItemStack stack) {
        var tag = stack.getTag();
        if (tag == null || !tag.contains(SIZE_ZERO_KEY)) return null;
        net.minecraft.world.item.ItemStack plain = stack.copy();
        var ptag = plain.getTag();
        if (ptag != null) {
            ptag.remove(SIZE_ZERO_KEY);
            if (ptag.isEmpty()) plain.setTag(null);
        }
        ItemStack wrapped = ItemStack.mcc$wrap(plain);
        if (wrapped == null) return null;
        ItemStack legacyStack = wrapped.copy();
        ItemStack.mcc$set$stackSize(legacyStack, 0);
        return legacyStack;
    }

    @Override
    public void set(net.minecraft.world.item.ItemStack stack) {
        ItemStack sizeZero = sizeZeroFromSync(stack);
        legacy.putStack(sizeZero != null ? sizeZero : ItemStack.mcc$wrap(stack));
    }

    @Override
    public void setByPlayer(net.minecraft.world.item.ItemStack stack) {
        set(stack);
    }

    @Override
    public net.minecraft.world.item.ItemStack remove(int amount) {
        return ItemStack.mcc$toModern(legacy.decrStackSize(amount));
    }

    @Override
    public boolean mayPlace(net.minecraft.world.item.ItemStack stack) {
        return legacy.isItemValid(ItemStack.mcc$wrap(stack));
    }

    @Override
    public int getMaxStackSize() {
        return legacy.getSlotStackLimit();
    }

    @Override
    public boolean mayPickup(Player player) {
        Boolean hooked = dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld.SLOT_TAKE.listed() ? dev.modding.legacyconnector.v1_7_10.bridge.CoremodSitesWorld.slotTake(legacy, player) : null;
        if (hooked != null) return hooked;
        return legacy.canTakeStack(player(player));
    }

    @Override
    public void onTake(Player player, net.minecraft.world.item.ItemStack stack) {
        legacy.onPickupFromSlot(player(player), ItemStack.mcc$wrap(stack));
    }

    @Override
    public void setChanged() {
        legacy.onSlotChanged();
    }

    @Override
    public boolean isActive() {
        return legacy.canBeHovered();
    }

    /**
     * The icon an empty slot shows: 1.7.10's {@code getBackgroundIconIndex()} (armor slots return {@code ItemArmor.func_94602_b}'s outlines,
     * mods' slots their own icon). Legacy item and block icons are sprites of the modern block atlas, so the icon's sprite id is drawn
     * from there; an icon on a texture of the mod's own ({@code setBackgroundIconTexture} to a plain PNG) has no atlas sprite and shows nothing.
     */
    @Override
    public com.mojang.datafixers.util.Pair<net.minecraft.resources.ResourceLocation, net.minecraft.resources.ResourceLocation> getNoItemIcon() {
        try {
            legacyconnector.v1_7_10.net.minecraft.util.IIcon icon = legacy.getBackgroundIconIndex();
            if (icon == null) return null;
            var texture = legacy.getBackgroundIconTexture();
            if (texture != null && !texture.getResourcePath().startsWith("textures/atlas/")) return null;
            String name = icon.mcc$modernName();
            if (name == null || name.isEmpty()) return null;
            var sprite = net.minecraft.resources.ResourceLocation.tryParse(name);
            return sprite == null ? null : com.mojang.datafixers.util.Pair.of(net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS, sprite);
        } catch (RuntimeException | LinkageError e) {
            logOnce(e);
            return null;
        }
    }
}
