package dev.modding.legacyconnector.core.scripts;

import com.google.gson.JsonObject;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.ShortTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;

/**
 * Legacy script stacks and liquids in Minecraft 1.20.1 form, using the 1.7.10 and 1.12.2 stack conversions.
 */
public final class ScriptStacks {
    private ScriptStacks() {}

    public static final Map<Integer, String> VANILLA_ENCHANTMENTS = Map.ofEntries(
            Map.entry(0, "protection"), Map.entry(1, "fire_protection"), Map.entry(2, "feather_falling"), Map.entry(3, "blast_protection"),
            Map.entry(4, "projectile_protection"), Map.entry(5, "respiration"), Map.entry(6, "aqua_affinity"), Map.entry(7, "thorns"),
            Map.entry(8, "depth_strider"), Map.entry(9, "frost_walker"), Map.entry(10, "binding_curse"), Map.entry(16, "sharpness"),
            Map.entry(17, "smite"), Map.entry(18, "bane_of_arthropods"), Map.entry(19, "knockback"), Map.entry(20, "fire_aspect"),
            Map.entry(21, "looting"), Map.entry(22, "sweeping_edge"), Map.entry(32, "efficiency"), Map.entry(33, "silk_touch"),
            Map.entry(34, "unbreaking"), Map.entry(35, "fortune"), Map.entry(48, "power"), Map.entry(49, "punch"), Map.entry(50, "flame"),
            Map.entry(51, "infinity"), Map.entry(61, "luck_of_the_sea"), Map.entry(62, "lure"), Map.entry(70, "mending"),
            Map.entry(71, "vanishing_curse"));

    private static volatile RegistryAccess scriptRegistries;

    public static void registries(RegistryAccess access) {
        scriptRegistries = access;
    }

    public static Tag toNbt(Object v) {
        if (v instanceof Map<?, ?> m) {
            CompoundTag t = new CompoundTag();
            for (var e : m.entrySet()) {
                Tag x = toNbt(e.getValue());
                if (x != null) t.put(String.valueOf(e.getKey()), x);
            }
            return t;
        }
        if (v instanceof List<?> l) {
            ListTag t = new ListTag();
            for (Object o : l) {
                Tag x = toNbt(o);
                if (x != null && (t.isEmpty() || t.getElementType() == x.getId())) t.add(x);
            }
            return t;
        }
        if (v instanceof String s) return StringTag.valueOf(s);
        if (v instanceof Boolean b) return ByteTag.valueOf(b);
        if (v instanceof Byte b) return ByteTag.valueOf(b);
        if (v instanceof Short s) return ShortTag.valueOf(s);
        if (v instanceof Integer i) return IntTag.valueOf(i);
        if (v instanceof Long l) return l == (int) (long) l ? IntTag.valueOf((int) (long) l) : LongTag.valueOf(l);
        if (v instanceof Float f) return FloatTag.valueOf(f);
        if (v instanceof Number n) {
            double d = n.doubleValue();
            if (d == Math.rint(d) && d >= Integer.MIN_VALUE && d <= Integer.MAX_VALUE) return IntTag.valueOf((int) d);
            return DoubleTag.valueOf(d);
        }
        return v == null ? null : StringTag.valueOf(String.valueOf(v));
    }

    public static Object fromNbt(Tag t) {
        if (t instanceof CompoundTag c) {
            Map<String, Object> out = new LinkedHashMap<>();
            for (String key : c.getAllKeys()) out.put(key, fromNbt(c.get(key)));
            return out;
        }
        if (t instanceof net.minecraft.nbt.CollectionTag<?> l) {
            List<Object> out = new java.util.ArrayList<>();
            for (Tag x : l) out.add(fromNbt(x));
            return out;
        }
        if (t instanceof StringTag s) return s.getAsString();
        if (t instanceof ByteTag b) return b.getAsByte();
        if (t instanceof ShortTag s) return s.getAsShort();
        if (t instanceof IntTag i) return i.getAsInt();
        if (t instanceof LongTag l) return l.getAsLong();
        if (t instanceof FloatTag f) return f.getAsFloat();
        if (t instanceof DoubleTag d) return d.getAsDouble();
        return null;
    }

    public record LegacyStack(String name, int meta, int count, Map<String, Object> tag) {}

    @SuppressWarnings("unchecked")
    public static LegacyStack legacy(String version, ItemStack stack) {
        if (stack == null || stack.isEmpty()) return null;
        try {
            if (version.startsWith("1.12")) {
                var l = dev.modding.legacyconnector.v1_12_2.bridge.Stacks1122.fromModern(stack);
                if (l != null && !l.isEmpty()) {
                    var name = legacyconnector.v1_12_2.net.minecraft.item.Item.REGISTRY.getNameForObject(l.getItem());
                    if (name != null) {
                        var tag = l.getTagCompound();
                        return new LegacyStack(name.toString(), l.getMetadata(), stack.getCount(),
                                tag == null ? null : (Map<String, Object>) fromNbt(tag.mcc$modern()));
                    }
                }
            } else if (version.startsWith("1.7")) {
                var l = legacyconnector.v1_7_10.net.minecraft.item.ItemStack.mcc$wrap(stack);
                if (l != null && l.getItem() != null) {
                    String name = legacyconnector.v1_7_10.net.minecraft.item.Item.itemRegistry.getNameForObject(l.getItem());
                    if (name != null) {
                        var tag = l.getTagCompound();
                        return new LegacyStack(name, l.getItemDamage(), stack.getCount(),
                                tag == null ? null : (Map<String, Object>) fromNbt(tag.mcc$modern()));
                    }
                }
            }
        } catch (RuntimeException | LinkageError e) {
            // fallback below
        }
        CompoundTag data = stack.getTag();
        return new LegacyStack(BuiltInRegistries.ITEM.getKey(stack.getItem()).toString(),
                stack.isDamageableItem() ? stack.getDamageValue() : 0,
                stack.getCount(), data == null ? null : (Map<String, Object>) fromNbt(data));
    }

    public static ItemStack stack(String version, String name, int meta, Map<String, Object> tag) {
        String full = name.indexOf(':') < 0 ? "minecraft:" + name : name;
        int m = Math.max(0, meta);
        CompoundTag nbt = tag == null ? new CompoundTag() : (CompoundTag) toNbt(tag);
        ItemStack out = null;
        try {
            if (version.startsWith("1.7")) {
                var item = dev.modding.legacyconnector.v1_7_10.bridge.ItemBridge.byName(full);
                if (item != null) {
                    var legacy = new legacyconnector.v1_7_10.net.minecraft.item.ItemStack(item, 1, m);
                    legacy.setTagCompound(new legacyconnector.v1_7_10.net.minecraft.nbt.NBTTagCompound(nbt.copy()));
                    out = legacy.mcc$modern().copy();
                    vanillaParts(nbt, out);
                }
            } else if (version.startsWith("1.12")) {
                var item = legacyconnector.v1_12_2.net.minecraft.item.Item.getByNameOrId(full);
                if (item != null) {
                    var legacy = new legacyconnector.v1_12_2.net.minecraft.item.ItemStack(item, 1, m);
                    legacy.setTagCompound(new legacyconnector.v1_12_2.net.minecraft.nbt.NBTTagCompound(nbt.copy()));
                    out = dev.modding.legacyconnector.v1_12_2.bridge.Stacks1122.toModern(legacy);
                    if (out != null && !out.isEmpty()) vanillaParts(nbt, out);
                }
            }
        } catch (RuntimeException | LinkageError e) {
            out = null;
        }
        if (out == null || out.isEmpty() || out.is(Items.BARRIER)) {
            String id = ItemLookup.modernId(name, meta, version);
            ResourceLocation key = id == null ? null : ResourceLocation.tryParse(id);
            Item item = key == null ? Items.AIR : BuiltInRegistries.ITEM.get(key);
            if (item == Items.AIR) return null;
            out = new ItemStack(item);
            if (!nbt.isEmpty()) out.setTag(nbt.copy());
            vanillaParts(nbt, out);
        }
        return out;
    }

    private static void vanillaParts(CompoundTag nbt, ItemStack out) {
        dev.modding.legacyconnector.v1_12_2.bridge.Stacks1122.displayToModern(nbt, out);
        try {
            if (nbt.contains("ench", Tag.TAG_LIST) || nbt.contains("StoredEnchantments", Tag.TAG_LIST)) {
                dev.modding.legacyconnector.v1_12_2.bridge.StoredEnchantments1122.anyToModern(nbt, out);
            }
        } catch (RuntimeException | LinkageError e) {
            // fallback to vanilla ids below
        }
        vanillaEnchantments(nbt, out, "ench");
        vanillaEnchantments(nbt, out, "StoredEnchantments");
    }

    private static void vanillaEnchantments(CompoundTag nbt, ItemStack out, String key) {
        if (!nbt.contains(key, Tag.TAG_LIST)) return;
        if (!EnchantmentHelper.getEnchantments(out).isEmpty()) return;
        ListTag list = nbt.getList(key, Tag.TAG_COMPOUND);
        Map<Enchantment, Integer> result = new LinkedHashMap<>();
        for (int i = 0; i < list.size(); i++) {
            CompoundTag e = list.getCompound(i);
            String name = e.contains("id", Tag.TAG_STRING) ? e.getString("id") : VANILLA_ENCHANTMENTS.get((int) e.getShort("id"));
            ResourceLocation id = name == null ? null : ResourceLocation.tryParse(name.indexOf(':') < 0 ? "minecraft:" + name : name);
            Enchantment ench = id == null ? null : BuiltInRegistries.ENCHANTMENT.getOptional(id).orElse(null);
            if (ench == null) return;
            int level = e.getShort("lvl");
            if (level > 0) result.put(ench, level);
        }
        if (!result.isEmpty()) EnchantmentHelper.setEnchantments(result, out);
    }

    public static ScriptRecipeJson.TagForm tagged(String version, String name, int meta, Map<String, Object> tag) {
        ItemStack stack = stack(version, name, meta, tag);
        if (stack == null) return null;
        CompoundTag data = stack.getTag();
        String partial = data == null || data.isEmpty() ? null : data.toString();
        JsonObject result = new JsonObject();
        if (partial != null) result.addProperty("nbt", partial);
        return new ScriptRecipeJson.TagForm(result, new JsonObject(), partial);
    }

    public static String fluid(String version, String liquid) {
        if (liquid == null || liquid.isEmpty()) return null;
        Fluid f = null;
        try {
            if (version.startsWith("1.7")) {
                var legacy = legacyconnector.v1_7_10.net.minecraftforge.fluids.FluidRegistry.getFluid(liquid);
                if (legacy != null) f = dev.modding.legacyconnector.v1_7_10.bridge.FluidBridge.modernOf(legacy);
            } else if (version.startsWith("1.12")) {
                var legacy = legacyconnector.v1_12_2.net.minecraftforge.fluids.FluidRegistry.getFluid(liquid);
                if (legacy != null) f = dev.modding.legacyconnector.v1_12_2.bridge.FluidBridge1122.modernOf(legacy);
            }
        } catch (RuntimeException | LinkageError e) {
            f = null;
        }
        if (f == null || f == Fluids.EMPTY) {
            ResourceLocation id = ResourceLocation.tryParse(liquid.indexOf(':') < 0 ? "minecraft:" + liquid.toLowerCase(Locale.ROOT) : liquid);
            if (id != null && BuiltInRegistries.FLUID.containsKey(id)) f = BuiltInRegistries.FLUID.get(id);
        }
        if (f == null || f == Fluids.EMPTY) return null;
        return BuiltInRegistries.FLUID.getKey(f).toString();
    }

    public static String fluid(String liquid) {
        return fluid("1.7.10", liquid);
    }
}
