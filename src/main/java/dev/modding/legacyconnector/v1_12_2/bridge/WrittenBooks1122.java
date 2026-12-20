package dev.modding.legacyconnector.v1_12_2.bridge;

import java.util.HashSet;
import java.util.Objects;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/**
 * Translates 1.12 written-book tags to Minecraft 1.20.1 written-book NBT.
 * On 1.20.1, written books natively store {@code title}, {@code author}, {@code pages},
 * {@code generation}, and {@code resolved} directly in {@link ItemStack#getTag()}.
 */
public final class WrittenBooks1122 {
    private WrittenBooks1122() {}
    private static final String[] KEYS = {"title", "author", "pages", "generation", "resolved"};

    public static boolean sameFields(CompoundTag a, CompoundTag b) {
        for (String key : KEYS) {
            if (!Objects.equals(a == null ? null : a.get(key), b == null ? null : b.get(key))) return false;
        }
        return true;
    }

    /** Apply unflushed legacy changes over newly received native data, preserving independent compound entries. */
    public static CompoundTag mergePending(CompoundTag seen, CompoundTag pending, CompoundTag nativeData) {
        var merged = nativeData == null ? new CompoundTag() : nativeData.copy();
        var keys = new HashSet<String>();
        if (seen != null) keys.addAll(seen.getAllKeys());
        if (pending != null) keys.addAll(pending.getAllKeys());
        for (String key : keys) {
            var old = seen == null ? null : seen.get(key);
            var changed = pending == null ? null : pending.get(key);
            if (Objects.equals(old, changed)) continue;
            if (changed == null) {
                merged.remove(key);
            } else if (changed instanceof CompoundTag changedCompound
                    && (old == null || old instanceof CompoundTag)
                    && (nativeData == null || nativeData.get(key) == null || nativeData.get(key) instanceof CompoundTag)) {
                merged.put(key, mergePending((CompoundTag) old, changedCompound,
                        nativeData == null ? null : (CompoundTag) nativeData.get(key)));
            } else {
                merged.put(key, changed.copy());
            }
        }
        return merged;
    }

    public static boolean hasLegacyBook(CompoundTag tag) {
        if (tag == null || !tag.contains("title", 8) || !tag.contains("author", 8) || !tag.contains("pages", 9)) return false;
        var pages = (ListTag) tag.get("pages");
        return pages.isEmpty() || pages.getElementType() == 8;
    }

    public static boolean missingRequiredField(CompoundTag tag) {
        return tag == null || !tag.contains("title") || !tag.contains("author") || !tag.contains("pages");
    }

    /** Ensures plain-text pages from 1.12 are valid JSON text components for 1.20.1 written books. */
    public static boolean toModern(CompoundTag tag, ItemStack out) {
        if (!out.is(Items.WRITTEN_BOOK) || !hasLegacyBook(tag)) return false;
        var pages = tag.getList("pages", 8);
        ListTag converted = new ListTag();
        for (int i = 0; i < pages.size(); i++) {
            String raw = pages.getString(i);
            if (!raw.startsWith("{") && !raw.startsWith("[") && !raw.startsWith("\"")) {
                converted.add(StringTag.valueOf(Component.Serializer.toJson(Component.literal(raw))));
            } else {
                converted.add(StringTag.valueOf(raw));
            }
        }
        CompoundTag outTag = out.getOrCreateTag();
        outTag.putString("title", tag.getString("title"));
        outTag.putString("author", tag.getString("author"));
        outTag.putInt("generation", tag.getInt("generation"));
        outTag.putBoolean("resolved", tag.getBoolean("resolved"));
        outTag.put("pages", converted);
        return true;
    }

    /** On 1.20.1, written book fields already reside in the item tag. */
    public static CompoundTag mergeFromModern(ItemStack stack, CompoundTag data) {
        return data;
    }
}
