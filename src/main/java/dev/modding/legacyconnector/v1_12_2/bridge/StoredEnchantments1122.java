package dev.modding.legacyconnector.v1_12_2.bridge;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import legacyconnector.v1_12_2.net.minecraft.enchantment.Enchantment;
import legacyconnector.v1_12_2.net.minecraft.item.ItemStack;
import legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

/**
 * Translates 1.12 enchantment NBT ({@code StoredEnchantments} on enchanted books and {@code ench} on other items)
 * to and from Minecraft 1.20.1 {@link EnchantmentHelper} enchantments ({@code StoredEnchantments} / {@code Enchantments}
 * with string IDs).
 */
public final class StoredEnchantments1122 {
    private static final String KEY = "StoredEnchantments";
    private static final String ENCH = "ench";

    private StoredEnchantments1122() {}

    public interface HarvestTool {
        void legacyconnector$snapshotEnchantments();
    }

    public static ListTag modifiedTags(dev.modding.legacyconnector.v1_7_10.bridge.CoremodSites.Site site,
            net.minecraft.world.item.ItemStack stack, ListTag tags) {
        var view = Stacks1122.view(stack);
        if (view.isEmpty()) return tags;
        var input = view.getEnchantmentTagList().copy();
        var result = (legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagList) site.modify(0, input, view);
        if (result.equals(view.getEnchantmentTagList())) return tags;
        var output = new ListTag();
        for (int i = 0; i < result.tagCount(); i++) {
            var tag = result.getCompoundTagAt(i);
            var id = modernId(Enchantment.getEnchantmentByID(tag.getShort("id")));
            if (id != null) output.add(EnchantmentHelper.storeEnchantment(id, tag.getShort("lvl")));
        }
        for (int i = 0; i < tags.size(); i++) {
            var tag = tags.getCompound(i);
            if (legacy(EnchantmentHelper.getEnchantmentId(tag)) == null) output.add(tag);
        }
        return output;
    }

    private static ResourceLocation modernId(Enchantment enchantment) {
        if (enchantment == null || enchantment.getRegistryName() == null) return null;
        return Enchantments1122.modernId(enchantment.getRegistryName());
    }

    private static Enchantment legacy(ResourceLocation id) {
        if (id == null) return null;
        Enchantment.getEnchantmentByID(0);
        for (Enchantment e : Enchantment.REGISTRY) {
            if (id.equals(modernId(e))) return e;
        }
        return null;
    }

    /** Apply the legacy hook to Forge's effective levels, retaining enchantments unknown to 1.12. */
    @SuppressWarnings("unchecked")
    public static Map<net.minecraft.world.item.enchantment.Enchantment, Integer> effective(net.minecraft.world.item.ItemStack stack,
            Map<net.minecraft.world.item.enchantment.Enchantment, Integer> levels) {
        var input = new LinkedHashMap<Enchantment, Integer>();
        var registry = BuiltInRegistries.ENCHANTMENT;
        var output = new LinkedHashMap<net.minecraft.world.item.enchantment.Enchantment, Integer>();
        levels.forEach((e, level) -> {
            var old = legacy(registry.getKey(e));
            if (old != null) input.put(old, level);
            else output.put(e, level);
        });
        var result = (Map<Enchantment, Integer>) CoremodSitesGame1122.ENCHANTMENT_MAP.modify(0, input, Stacks1122.view(stack));
        if (levels.isEmpty() && result.isEmpty()) return levels;
        result.forEach((e, level) -> {
            var id = modernId(e);
            if (id != null) registry.getOptional(id).ifPresent(key -> output.put(key, level));
        });
        return output;
    }

    public static boolean toModern(CompoundTag tag, net.minecraft.world.item.ItemStack stack) {
        return toModern(tag, stack, KEY);
    }

    public static boolean enchToModern(CompoundTag tag, net.minecraft.world.item.ItemStack stack) {
        return toModern(tag, stack, ENCH);
    }

    /** Returns a snapshot of the stack's modern enchantments for change tracking. */
    public static Map<net.minecraft.world.item.enchantment.Enchantment, Integer> snapshot(net.minecraft.world.item.ItemStack stack) {
        return EnchantmentHelper.getEnchantments(stack);
    }

    public static boolean anyToModern(CompoundTag tag, net.minecraft.world.item.ItemStack stack) {
        return stack.is(Items.ENCHANTED_BOOK) ? toModern(tag, stack) : enchToModern(tag, stack);
    }

    public static String keyFor(net.minecraft.world.item.ItemStack stack) {
        return stack.is(Items.ENCHANTED_BOOK) ? KEY : ENCH;
    }

    private static boolean toModern(CompoundTag tag, net.minecraft.world.item.ItemStack stack, String key) {
        if (tag == null || !tag.contains(key, 9)) return true;
        Map<net.minecraft.world.item.enchantment.Enchantment, Integer> current = new LinkedHashMap<>(EnchantmentHelper.getEnchantments(stack));
        // Replace representable entries; keep newer enchantments that 1.12 cannot name.
        current.entrySet().removeIf(entry -> {
            ResourceLocation id = BuiltInRegistries.ENCHANTMENT.getKey(entry.getKey());
            return legacy(id) != null;
        });
        ListTag list = tag.getList(key, 10);
        for (int i = 0; i < list.size(); i++) {
            CompoundTag entry = list.getCompound(i);
            if (!entry.contains("id", 99) || !entry.contains("lvl", 99)) continue;
            ResourceLocation id = modernId(Enchantment.getEnchantmentByID(entry.getShort("id")));
            if (id == null) continue;
            net.minecraft.world.item.enchantment.Enchantment modern = BuiltInRegistries.ENCHANTMENT.getOptional(id).orElse(null);
            int level = entry.getShort("lvl");
            if (modern != null && level > 0) {
                current.put(modern, level);
            }
        }
        EnchantmentHelper.setEnchantments(current, stack);
        return true;
    }

    public static void fromModern(net.minecraft.world.item.ItemStack stack, ItemStack out) {
        NBTTagCompound tag = out.getTagCompound();
        CompoundTag data = mergeFromModern(stack, tag == null ? null : tag.mcc$modern());
        if (data != null && !data.isEmpty()) out.setTagCompound(new NBTTagCompound(data));
        else if (tag != null) out.setTagCompound(null);
    }

    public static void enchFromModern(net.minecraft.world.item.ItemStack stack, ItemStack out) {
        NBTTagCompound tag = out.getTagCompound();
        CompoundTag data = merge(stack, tag == null ? null : tag.mcc$modern(), ENCH);
        if (data != null && !data.isEmpty()) out.setTagCompound(new NBTTagCompound(data));
        else if (tag != null) out.setTagCompound(null);
    }

    public static CompoundTag mergeFromModern(net.minecraft.world.item.ItemStack stack, CompoundTag existing) {
        return stack.is(Items.ENCHANTED_BOOK) ? merge(stack, existing, KEY) : merge(stack, existing, ENCH);
    }

    private static CompoundTag merge(net.minecraft.world.item.ItemStack stack, CompoundTag existing, String key) {
        Map<net.minecraft.world.item.enchantment.Enchantment, Integer> modern = EnchantmentHelper.getEnchantments(stack);
        if (modern.isEmpty()) {
            return existing == null ? null : existing.copy();
        }
        CompoundTag data = existing == null ? new CompoundTag() : existing.copy();
        ListTag result = new ListTag();
        Map<Integer, Integer> nativeLevels = new HashMap<>();
        for (var entry : modern.entrySet()) {
            ResourceLocation id = BuiltInRegistries.ENCHANTMENT.getKey(entry.getKey());
            Enchantment enchantment = legacy(id);
            int numeric = enchantment == null ? -1 : Enchantment.getEnchantmentID(enchantment);
            if (numeric >= 0 && numeric <= Short.MAX_VALUE && entry.getValue() <= Short.MAX_VALUE) {
                nativeLevels.put(numeric, entry.getValue());
            }
        }
        Set<Integer> emitted = new HashSet<>();
        if (data.contains(key, 9)) {
            ListTag old = data.getList(key, 10);
            Map<Integer, Integer> lastLevels = new HashMap<>();
            for (int i = 0; i < old.size(); i++) {
                CompoundTag entry = old.getCompound(i);
                if (entry.contains("id", 99)) lastLevels.put((int) entry.getShort("id"), (int) entry.getShort("lvl"));
            }
            for (int i = 0; i < old.size(); i++) {
                CompoundTag entry = old.getCompound(i);
                int numeric = entry.getShort("id");
                var oldEnchant = entry.contains("id", 99) ? Enchantment.getEnchantmentByID(numeric) : null;
                var oldId = modernId(oldEnchant);
                Integer level = oldId == null ? null : nativeLevels.get(numeric);
                if (level != null) {
                    CompoundTag copy = entry.copy();
                    if (!level.equals(lastLevels.get(numeric))) copy.putShort("lvl", level.shortValue());
                    result.add(copy);
                    emitted.add(numeric);
                } else if (oldId == null || BuiltInRegistries.ENCHANTMENT.getOptional(oldId).isEmpty()) {
                    result.add(entry.copy());
                }
            }
        }
        for (var entry : nativeLevels.entrySet()) {
            if (emitted.contains(entry.getKey())) continue;
            CompoundTag e = new CompoundTag();
            e.putShort("id", entry.getKey().shortValue());
            e.putShort("lvl", entry.getValue().shortValue());
            result.add(e);
        }
        if (!result.isEmpty()) data.put(key, result);
        else data.remove(key);
        return data;
    }
}
