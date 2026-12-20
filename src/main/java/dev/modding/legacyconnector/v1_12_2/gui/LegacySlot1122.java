package dev.modding.legacyconnector.v1_12_2.gui;

import legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import dev.modding.legacyconnector.v1_12_2.bridge.EntityBridge1122;
import dev.modding.legacyconnector.v1_12_2.bridge.Stacks1122;

/**
 * Modern slot delegating every decision to a 1.12.2 slot (validation, stack limits, pickup hooks, enabled state).
 *
 * <p>1.12 stacks are converted, not shared, so the modern stack handed out by {@link #getItem} is cached while the legacy stack stays
 * the same: modern menu code changes that stack in place and then calls {@link #setChanged}, which writes the change back.</p>
 */
public final class LegacySlot1122 extends Slot {
    private final legacyconnector.v1_12_2.net.minecraft.inventory.Slot legacy;
    private ItemStack cachedLegacy;
    private int cachedCount;
    private int cachedMeta;
    /** The legacy stack's NBT when the modern stack was made (a copy; null for none): a mod that edits the stack's tag in place (Wizardry's arcane workbench writes the wand's spells) changes neither count nor metadata. */
    private net.minecraft.nbt.CompoundTag cachedTag;
    private net.minecraft.world.item.ItemStack cachedModern = net.minecraft.world.item.ItemStack.EMPTY;
    private int handedCount;
    private boolean logged;

    public LegacySlot1122(legacyconnector.v1_12_2.net.minecraft.inventory.Slot legacy) {
        super(LegacyInventory1122.of(legacy.inventory), legacy.getSlotIndex(), legacy.xPos, legacy.yPos);
        this.legacy = legacy;
    }

    public legacyconnector.v1_12_2.net.minecraft.inventory.Slot legacy() {
        return legacy;
    }

    /** 1.12 containers move slots after construction (xPos/yPos); the modern slot's position is what hit testing and drawing read. */
    public void syncPosition() {
        if (x != legacy.xPos) x = legacy.xPos;
        if (y != legacy.yPos) y = legacy.yPos;
    }

    private static EntityPlayer player(Player p) {
        return EntityBridge1122.wrap(p) instanceof EntityPlayer ep ? ep : null;
    }

    private ItemStack legacyStack() {
        try {
            ItemStack s = legacy.getStack();
            return s == null ? ItemStack.EMPTY : s;
        } catch (RuntimeException | LinkageError e) {
            // a slot whose inventory is smaller than the container assumed (client/server mismatch) shows as empty
            if (!logged) {
                logged = true;
                org.slf4j.LoggerFactory.getLogger("LegacyConnector/Gui").warn("Legacy slot {} of {} cannot be read: {}", legacy.slotNumber, legacy.getClass().getName(), e.toString());
            }
            return ItemStack.EMPTY;
        }
    }

    private static net.minecraft.nbt.CompoundTag tagOf(ItemStack s) {
        if (s == null || s.isEmpty()) return null;
        var tag = s.getTagCompound();
        if (tag == null) return null;
        var modern = tag.mcc$modern();
        return modern == null || modern.isEmpty() ? null : modern;
    }

    @Override
    public net.minecraft.world.item.ItemStack getItem() {
        ItemStack s = legacyStack();
        // while the legacy stack is unchanged the same modern stack is returned, also after modern code changed it in place
        net.minecraft.nbt.CompoundTag nowTag = tagOf(s);
        if (s != cachedLegacy || s.getCount() != cachedCount || s.getMetadata() != cachedMeta || !java.util.Objects.equals(nowTag, cachedTag)) {
            cachedLegacy = s;
            cachedCount = s.getCount();
            cachedMeta = s.getMetadata();
            cachedTag = nowTag == null ? null : nowTag.copy();
            cachedModern = Stacks1122.toModern(s);
            handedCount = cachedModern.getCount();
        }
        return cachedModern;
    }

    @Override
    public void set(net.minecraft.world.item.ItemStack stack) {
        legacy.putStack(Stacks1122.fromModern(stack));
        cachedLegacy = null;
    }

    @Override
    public void setByPlayer(net.minecraft.world.item.ItemStack stack) {
        set(stack);
    }

    @Override
    public net.minecraft.world.item.ItemStack remove(int amount) {
        cachedLegacy = null;
        return Stacks1122.toModern(legacy.decrStackSize(amount));
    }

    @Override
    public boolean mayPlace(net.minecraft.world.item.ItemStack stack) {
        return legacy.isItemValid(Stacks1122.fromModern(stack));
    }

    @Override
    public int getMaxStackSize() {
        return legacy.getSlotStackLimit();
    }

    @Override
    public int getMaxStackSize(net.minecraft.world.item.ItemStack stack) {
        return Math.min(legacy.getItemStackLimit(Stacks1122.fromModern(stack)), stack.getMaxStackSize());
    }

    @Override
    public boolean mayPickup(Player player) {
        EntityPlayer p = player(player);
        return p == null || legacy.canTakeStack(p);
    }

    @Override
    public void onTake(Player player, net.minecraft.world.item.ItemStack stack) {
        EntityPlayer p = player(player);
        if (p != null) legacy.onTake(p, Stacks1122.fromModern(stack));
    }

    @Override
    public void onQuickCraft(net.minecraft.world.item.ItemStack moved, net.minecraft.world.item.ItemStack original) {
        legacy.onSlotChange(Stacks1122.fromModern(moved), Stacks1122.fromModern(original));
    }

    /** Writes a stack the modern code changed in place back into the legacy inventory before telling the legacy slot. */
    @Override
    public void setChanged() {
        if (cachedLegacy != null && cachedLegacy == legacyStack() && cachedModern.getCount() != handedCount) {
            net.minecraft.world.item.ItemStack changed = cachedModern;
            cachedLegacy = null;
            legacy.putStack(changed.isEmpty() ? ItemStack.EMPTY : Stacks1122.fromModern(changed));
            return;
        }
        legacy.onSlotChanged();
    }

    @Override
    public boolean isActive() {
        return legacy.isEnabled();
    }

    /** Forge's background sprite name ({@code modid:items/x}) on the block atlas: a mod's sprite keeps its name, vanilla's folders were renamed. */
    @Override
    public com.mojang.datafixers.util.Pair<net.minecraft.resources.ResourceLocation, net.minecraft.resources.ResourceLocation> getNoItemIcon() {
        String name = legacy.getSlotTexture();
        net.minecraft.resources.ResourceLocation atlas = net.minecraft.world.inventory.InventoryMenu.BLOCK_ATLAS;
        // a mod that draws its own sprite (AE2's size-one slots, BuildCraft's filtered buffer) overrides these; the base's answers are
        // the name above on the blocks atlas, so only an override is asked
        Class<?> type = legacy.getClass();
        if (dev.modding.legacyconnector.v1_12_2.entity.Hosts1122.overrides(type, "getBackgroundSprite")) {
            var sprite = legacy.getBackgroundSprite();
            name = sprite == null ? null : sprite.getIconName();
        }
        if (name == null || name.isEmpty()) return null;
        if (dev.modding.legacyconnector.v1_12_2.entity.Hosts1122.overrides(type, "getBackgroundLocation")) {
            var location = legacy.getBackgroundLocation();
            if (location != null) atlas = location.mcc$modern();
        }
        return com.mojang.datafixers.util.Pair.of(atlas, dev.modding.legacyconnector.v1_12_2.client.Sprites1122.modernName(name));
    }

    /** Whether two slots share an inventory (a mod's slot may compare its own wrapper); the base answer is the same as the modern one. */
    @Override
    public boolean isSameInventory(Slot other) {
        return other instanceof LegacySlot1122 o ? legacy.isSameInventory(o.legacy) : super.isSameInventory(other);
    }
}
