package dev.modding.legacyconnector.v1_12_2.advancement;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonNull;
import com.google.gson.JsonObject;
import com.google.gson.JsonPrimitive;

/**
 * The 1.12 advancement JSON of objects a mod built in code (criterion instances, predicates, registry objects): what 1.12's deserializers
 * would read back into the same objects. A mod that builds an advancement in code ({@code new Advancement.Builder(...)}) hands the layer
 * these objects; written as 1.12 JSON they take the same conversion as the advancement files of the mods' jars ({@link AdvancementConverter1122}).
 */
public final class LegacyJson1122 {
    private LegacyJson1122() {}

    /** An object as 1.12 JSON: null and "any" predicates as JSON null (left out of objects). */
    public static JsonElement of(Object o) {
        if (o == null) return JsonNull.INSTANCE;
        if (o instanceof JsonElement j) return j;
        if (o instanceof String s) return new JsonPrimitive(s);
        if (o instanceof Number n) return new JsonPrimitive(n);
        if (o instanceof Boolean b) return new JsonPrimitive(b);
        if (o instanceof legacyconnector.v1_12_2.net.minecraft.util.ResourceLocation rl) return new JsonPrimitive(rl.toString());
        if (o instanceof legacyconnector.v1_12_2.net.minecraft.advancements.critereon.MinMaxBounds b) return b.mcc$json();
        if (o instanceof legacyconnector.v1_12_2.net.minecraft.advancements.critereon.ItemPredicate p) return p.mcc$json();
        if (o instanceof legacyconnector.v1_12_2.net.minecraft.advancements.critereon.EntityPredicate p) return p.mcc$json();
        if (o instanceof legacyconnector.v1_12_2.net.minecraft.advancements.critereon.LocationPredicate p) return p.mcc$json();
        if (o instanceof legacyconnector.v1_12_2.net.minecraft.advancements.critereon.DistancePredicate p) return p.mcc$json();
        if (o instanceof legacyconnector.v1_12_2.net.minecraft.advancements.critereon.MobEffectsPredicate p) return p.mcc$json();
        if (o instanceof legacyconnector.v1_12_2.net.minecraft.advancements.critereon.DamagePredicate p) return p.mcc$json();
        if (o instanceof legacyconnector.v1_12_2.net.minecraft.advancements.critereon.DamageSourcePredicate p) return p.mcc$json();
        if (o instanceof legacyconnector.v1_12_2.net.minecraft.advancements.critereon.EnchantmentPredicate p) return p.mcc$json();
        if (o instanceof legacyconnector.v1_12_2.net.minecraft.advancements.critereon.NBTPredicate p) return p.mcc$json();
        if (o instanceof Object[] array) {
            JsonArray out = new JsonArray();
            for (Object e : array) {
                JsonElement j = of(e);
                if (!j.isJsonNull()) out.add(j);
            }
            return out;
        }
        String name = name(o);
        return name == null ? JsonNull.INSTANCE : new JsonPrimitive(name);
    }

    /** The registry name 1.12 JSON uses for a registry object (block, item, biome, potion, potion type, enchantment, dimension, recipe). */
    public static String name(Object o) {
        Object id = null;
        try {
            if (o instanceof legacyconnector.v1_12_2.net.minecraft.block.Block b) id = legacyconnector.v1_12_2.net.minecraft.block.Block.REGISTRY.getNameForObject(b);
            else if (o instanceof legacyconnector.v1_12_2.net.minecraft.item.Item i) id = legacyconnector.v1_12_2.net.minecraft.item.Item.REGISTRY.getNameForObject(i);
            else if (o instanceof legacyconnector.v1_12_2.net.minecraft.world.biome.Biome b) id = legacyconnector.v1_12_2.net.minecraft.world.biome.Biome.REGISTRY.getNameForObject(b);
            else if (o instanceof legacyconnector.v1_12_2.net.minecraft.potion.PotionType p) id = legacyconnector.v1_12_2.net.minecraft.potion.PotionType.REGISTRY.getNameForObject(p);
            else if (o instanceof legacyconnector.v1_12_2.net.minecraft.potion.Potion p) id = legacyconnector.v1_12_2.net.minecraft.potion.Potion.REGISTRY.getNameForObject(p);
            else if (o instanceof legacyconnector.v1_12_2.net.minecraft.enchantment.Enchantment e) id = legacyconnector.v1_12_2.net.minecraft.enchantment.Enchantment.REGISTRY.getNameForObject(e);
            else if (o instanceof legacyconnector.v1_12_2.net.minecraft.world.DimensionType d) id = d.getName();
            else if (o instanceof legacyconnector.v1_12_2.net.minecraft.item.crafting.IRecipe r) id = r.getRegistryName();
        } catch (RuntimeException | LinkageError e) {
            return null;
        }
        return id == null ? null : id.toString();
    }

    /** A JSON object of key, value pairs; values that are null or "any" are left out, as 1.12 left them out of its files. */
    public static JsonObject obj(Object... keysAndValues) {
        JsonObject out = new JsonObject();
        for (int i = 0; i + 1 < keysAndValues.length; i += 2) put(out, (String) keysAndValues[i], keysAndValues[i + 1]);
        return out;
    }

    public static void put(JsonObject into, String key, Object value) {
        JsonElement j = of(value);
        if (!j.isJsonNull()) into.add(key, j);
    }

    /** A block state condition ({@code "state": {"property": "value"}}) of a property-to-value map, as 1.12's enter_block and placed_block read it. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    public static JsonElement state(java.util.Map<?, ?> properties) {
        if (properties == null || properties.isEmpty()) return JsonNull.INSTANCE;
        JsonObject out = new JsonObject();
        for (var e : properties.entrySet()) {
            if (!(e.getKey() instanceof legacyconnector.v1_12_2.net.minecraft.block.properties.IProperty p) || e.getValue() == null) continue;
            out.addProperty(p.getName(), p.getName((Comparable) e.getValue()));
        }
        return out;
    }
}
