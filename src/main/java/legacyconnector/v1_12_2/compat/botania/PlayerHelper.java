package legacyconnector.v1_12_2.compat.botania;

import java.util.function.Predicate;
import legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayer;
import legacyconnector.v1_12_2.net.minecraft.entity.player.EntityPlayerMP;
import legacyconnector.v1_12_2.net.minecraft.item.Item;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraft.util.EnumHand;
import legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation;

/** 1.12.2's helper for held items and ammunition. */
public final class PlayerHelper {
    private PlayerHelper() {}

    private static ItemStack held(EntityPlayer player, Predicate<ItemStack> wanted) {
        for (EnumHand hand : EnumHand.values()) {
            ItemStack s = player.getHeldItem(hand);
            if (!s.isEmpty() && wanted.test(s)) return s;
        }
        return ItemStack.EMPTY;
    }

    /** Whether the stack's item is of the class: an add-on's class, or one of the hosted version's items seen through its 1.12.2 stand-in. */
    private static boolean is(ItemStack stack, Class<?> type) {
        return dev.modding.legacyconnector.core.crossversion.CrossVersion.is(stack.getItem(), type);
    }

    public static boolean hasAnyHeldItem(EntityPlayer player) {
        return !held(player, s -> true).isEmpty();
    }

    public static boolean hasHeldItem(EntityPlayer player, Item item) {
        return !getFirstHeldItem(player, item).isEmpty();
    }

    public static boolean hasHeldItemClass(EntityPlayer player, Item template) {
        return hasHeldItemClass(player, template.getClass());
    }

    public static boolean hasHeldItemClass(EntityPlayer player, Class<?> type) {
        return !getFirstHeldItemClass(player, type).isEmpty();
    }

    public static ItemStack getFirstHeldItem(EntityPlayer player, Item item) {
        return held(player, s -> s.getItem() == item);
    }

    public static ItemStack getFirstHeldItemClass(EntityPlayer player, Class<?> type) {
        return held(player, s -> is(s, type));
    }

    public static ItemStack getAmmo(EntityPlayer player, Predicate<ItemStack> ammo) {
        ItemStack held = held(player, ammo);
        if (!held.isEmpty()) return held;
        for (int i = 0; i < EntityPlayer.mcc$get$inventory(player).getSizeInventory(); i++) {
            ItemStack s = EntityPlayer.mcc$get$inventory(player).getStackInSlot(i);
            if (!s.isEmpty() && ammo.test(s)) return s;
        }
        return ItemStack.EMPTY;
    }

    public static boolean hasAmmo(EntityPlayer player, Predicate<ItemStack> ammo) {
        return !getAmmo(player, ammo).isEmpty();
    }

    public static void consumeAmmo(EntityPlayer player, Predicate<ItemStack> ammo) {
        ItemStack s = getAmmo(player, ammo);
        if (!s.isEmpty()) s.shrink(1);
    }

    public static boolean hasItem(EntityPlayer player, Predicate<ItemStack> wanted) {
        for (int i = 0; i < EntityPlayer.mcc$get$inventory(player).getSizeInventory(); i++) {
            ItemStack s = EntityPlayer.mcc$get$inventory(player).getStackInSlot(i);
            if (!s.isEmpty() && wanted.test(s)) return true;
        }
        return false;
    }

    public static void grantCriterion(EntityPlayerMP player, ResourceLocation advancement, String criterion) {
        if (!(player.mcc$entity instanceof net.minecraft.server.level.ServerPlayer p) || p.getServer() == null) return;
        var holder = p.getServer().getAdvancements().getAdvancement(advancement.mcc$modern());
        if (holder != null) p.getAdvancements().award(holder, criterion);
    }
}
