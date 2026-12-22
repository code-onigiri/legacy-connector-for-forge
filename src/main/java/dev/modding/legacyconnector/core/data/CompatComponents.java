package dev.modding.legacyconnector.core.data;

import dev.modding.legacyconnector.mixin.ItemStackItemAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

/**
 * Carries legacy item state on Forge 1.20.1 {@link ItemStack} NBT tags.
 * In Minecraft 1.20.1, {@link ItemStack} stores custom data directly in {@link CompoundTag}
 * rather than 1.21 DataComponents.
 */
public final class CompatComponents {
    /** NBT key storing unflattened legacy item metadata on a modern 1.20.1 ItemStack. */
    public static final String LEGACY_META_KEY = "legacyconnector:legacy_meta";

    private CompatComponents() {}

    /** Forge reads the registry delegate, not the vanilla item field, when a live stack changes subtype. */
    public static void switchVariant(ItemStack stack, Item variant) {
        var delegate = ForgeRegistries.ITEMS.getDelegateOrThrow(variant);
        var access = (ItemStackItemAccess) (Object) stack;
        access.legacyconnector$setItem(variant);
        access.legacyconnector$setDelegate(delegate);
    }

    public static Integer getLegacyMeta(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        CompoundTag tag = stack.getTag();
        if (tag == null || !tag.contains(LEGACY_META_KEY, Tag.TAG_INT)) return null;
        return tag.getInt(LEGACY_META_KEY);
    }

    public static int getLegacyMetaOrDefault(ItemStack stack, int defaultValue) {
        Integer v = getLegacyMeta(stack);
        return v != null ? v : defaultValue;
    }

    public static void setLegacyMeta(ItemStack stack, int meta) {
        if (stack == null || stack.isEmpty()) return;
        stack.getOrCreateTag().putInt(LEGACY_META_KEY, meta);
    }

    public static void removeLegacyMeta(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return;
        CompoundTag tag = stack.getTag();
        if (tag == null) return;
        tag.remove(LEGACY_META_KEY);
        if (tag.isEmpty()) stack.setTag(null);
    }

    public static boolean hasLegacyMeta(ItemStack stack) {
        if (stack == null || stack.isEmpty()) return false;
        CompoundTag tag = stack.getTag();
        return tag != null && tag.contains(LEGACY_META_KEY, Tag.TAG_INT);
    }
}
