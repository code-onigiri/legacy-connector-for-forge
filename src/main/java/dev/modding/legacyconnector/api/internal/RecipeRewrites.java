package dev.modding.legacyconnector.api.internal;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.PackType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import dev.modding.legacyconnector.core.pack.GeneratedPack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * {@link dev.modding.legacyconnector.api.LegacyRecipes}: addon groups and result swaps, applied to the translated legacy recipes of the
 * generated recipe pack by a recipe contributor that runs after the legacy ones (it is added on the first call, after mod construction).
 */
public final class RecipeRewrites {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/AddonRecipes");
    private static final Gson GSON = new GsonBuilder().disableHtmlEscaping().create();
    /** Tag -> item ids, in declaration order. */
    private static final Map<ResourceLocation, Set<ResourceLocation>> GROUPS = new LinkedHashMap<>();
    /** Item id -> the id recipes make instead. */
    private static final Map<String, String> RESULTS = new LinkedHashMap<>();
    private static boolean registered;
    /** Item -> the other items of its groups, built on first use after a change ({@link #sameAs}). */
    private static volatile Map<Item, List<Item>> sameAs;
    private static volatile boolean anyResult;

    private RecipeRewrites() {}

    public static synchronized void sameThing(ResourceLocation tag, Collection<ResourceLocation> items) {
        if (tag == null || items == null) throw new IllegalArgumentException("tag and items are required");
        GROUPS.computeIfAbsent(tag, t -> new LinkedHashSet<>()).addAll(items);
        sameAs = null;
        register();
    }

    public static synchronized void resultAs(ResourceLocation from, ResourceLocation to) {
        if (from == null || to == null) throw new IllegalArgumentException("from and to are required");
        if (!from.equals(to)) RESULTS.putIfAbsent(from.toString(), to.toString());
        anyResult = !RESULTS.isEmpty();
        register();
    }

    /**
     * The other items of {@code item}'s group ({@link #sameThing}; the first declared when it is in two), in declaration order; empty when
     * it is in none. For recipes
     * whose matching runs the legacy mod's own code (1.12.2's legacy-backed recipes), which the rewritten ingredients do not reach.
     */
    public static List<Item> sameAs(Item item) {
        Map<Item, List<Item>> map = sameAs;
        if (map == null) map = buildSameAs();
        List<Item> others = map.get(item);
        return others == null ? List.of() : others;
    }

    private static synchronized Map<Item, List<Item>> buildSameAs() {
        if (sameAs != null) return sameAs;
        Map<Item, Set<Item>> out = new java.util.HashMap<>();
        for (Set<ResourceLocation> group : GROUPS.values()) {
            List<Item> items = new ArrayList<>();
            for (ResourceLocation id : group) {
                if (BuiltInRegistries.ITEM.containsKey(id)) items.add(BuiltInRegistries.ITEM.get(id));
            }
            // an item in two groups takes the first one declared, as its recipe ingredients do
            for (Item a : items) {
                if (out.containsKey(a)) continue;
                Set<Item> others = new LinkedHashSet<>(items);
                others.remove(a);
                out.put(a, others);
            }
        }
        Map<Item, List<Item>> frozen = new java.util.HashMap<>();
        out.forEach((k, v) -> frozen.put(k, List.copyOf(v)));
        sameAs = Map.copyOf(frozen);
        return sameAs;
    }

    /** Whether any group is declared. */
    public static boolean anyGroup() {
        return !GROUPS.isEmpty();
    }

    /**
     * {@code made} with its item swapped as {@link #resultAs} declares (count kept, components dropped, as in the rewritten recipe), or
     * {@code made} itself: for legacy-backed recipes, whose result the mod's own code makes.
     */
    public static ItemStack swapped(ItemStack made) {
        if (!anyResult || made == null || made.isEmpty()) return made;
        String to;
        synchronized (RecipeRewrites.class) {
            to = RESULTS.get(BuiltInRegistries.ITEM.getKey(made.getItem()).toString());
        }
        if (to == null) return made;
        ResourceLocation id = new ResourceLocation(to);
        if (!BuiltInRegistries.ITEM.containsKey(id)) return made;
        return new ItemStack(BuiltInRegistries.ITEM.get(id), made.getCount());
    }

    private static void register() {
        if (registered) return;
        registered = true;
        GeneratedPack.addRecipeContributor(RecipeRewrites::contribute);
    }

    static synchronized void contribute(PackType type, Map<String, Supplier<byte[]>> out) {
        if (type != PackType.SERVER_DATA || (GROUPS.isEmpty() && RESULTS.isEmpty())) return;
        Map<String, String> tagOf = new LinkedHashMap<>();
        for (var g : GROUPS.entrySet()) {
            Set<String> items = new LinkedHashSet<>();
            Set<String> blocks = new LinkedHashSet<>();
            for (ResourceLocation id : g.getValue()) {
                if (!BuiltInRegistries.ITEM.containsKey(id)) continue;
                items.add(id.toString());
                tagOf.putIfAbsent(id.toString(), g.getKey().toString());
                if (BuiltInRegistries.ITEM.get(id) instanceof BlockItem bi) blocks.add(BuiltInRegistries.BLOCK.getKey(bi.getBlock()).toString());
            }
            if (items.isEmpty()) continue;
            putTag(out, "item", g.getKey(), items);
            if (!blocks.isEmpty()) putTag(out, "block", g.getKey(), blocks);
        }
        Map<String, String> results = new LinkedHashMap<>();
        for (var e : RESULTS.entrySet()) {
            if (BuiltInRegistries.ITEM.containsKey(new ResourceLocation(e.getValue()))) results.put(e.getKey(), e.getValue());
        }
        int widened = 0;
        int swapped = 0;
        for (String path : new ArrayList<>(out.keySet())) {
            if (!path.startsWith("data/") || !path.contains("/recipes/") || !path.endsWith(".json")) continue;
            try {
                JsonElement json = JsonParser.parseString(new String(out.get(path).get(), StandardCharsets.UTF_8));
                if (!json.isJsonObject()) continue;
                JsonObject recipe = json.getAsJsonObject();
                boolean w = !tagOf.isEmpty() && widen(recipe, tagOf);
                boolean s = !results.isEmpty() && swapResult(recipe, results);
                if (!w && !s) continue;
                byte[] bytes = GSON.toJson(recipe).getBytes(StandardCharsets.UTF_8);
                out.put(path, () -> bytes);
                if (w) widened++;
                if (s) swapped++;
            } catch (RuntimeException e) {
                LOG.debug("Could not read generated recipe {}: {}", path, e.toString());
            }
        }
        LOG.info("Addon recipe changes: {} shared group(s) of {} item(s), {} legacy recipe(s) take a group; {} result swap(s), {} recipe(s) changed",
                GROUPS.size(), tagOf.size(), widened, results.size(), swapped);
    }

    /** Rewrites the ingredients (never the result): an ingredient naming a grouped item takes the group's tag. */
    static boolean widen(JsonObject recipe, Map<String, String> tagOf) {
        boolean changed = false;
        if (recipe.has("key") && recipe.get("key").isJsonObject()) {
            JsonObject key = recipe.getAsJsonObject("key");
            for (String k : new ArrayList<>(key.keySet())) {
                JsonElement w = widenIngredient(key.get(k), tagOf);
                if (w != null) {
                    key.add(k, w);
                    changed = true;
                }
            }
        }
        if (recipe.has("ingredients") && recipe.get("ingredients").isJsonArray()) {
            JsonArray list = recipe.getAsJsonArray("ingredients");
            for (int i = 0; i < list.size(); i++) {
                JsonElement w = widenIngredient(list.get(i), tagOf);
                if (w != null) {
                    list.set(i, w);
                    changed = true;
                }
            }
        }
        if (recipe.has("ingredient")) {
            JsonElement w = widenIngredient(recipe.get("ingredient"), tagOf);
            if (w != null) {
                recipe.add("ingredient", w);
                changed = true;
            }
        }
        return changed;
    }

    /** The widened ingredient, or null when nothing changes. Item ingredients with components (a legacy subtype) stay as they are. */
    static JsonElement widenIngredient(JsonElement ing, Map<String, String> tagOf) {
        if (ing == null) return null;
        if (ing.isJsonArray()) {
            JsonArray arr = ing.getAsJsonArray();
            boolean changed = false;
            JsonArray copy = new JsonArray();
            for (JsonElement e : arr) {
                JsonElement w = widenIngredient(e, tagOf);
                copy.add(w != null ? w : e);
                changed |= w != null;
            }
            return changed ? copy : null;
        }
        if (!ing.isJsonObject()) return null;
        JsonObject o = ing.getAsJsonObject();
        if (o.has("children")) {
            JsonElement w = widenIngredient(o.get("children"), tagOf);
            if (w == null) return null;
            JsonObject copy = o.deepCopy();
            copy.add("children", w);
            return copy;
        }
        if (o.size() != 1 || !o.has("item") || !o.get("item").isJsonPrimitive()) return null;
        String tag = tagOf.get(o.get("item").getAsString());
        if (tag == null) return null;
        JsonObject t = new JsonObject();
        t.addProperty("tag", tag);
        return t;
    }

    /** Replaces the result's item ({@code result.id}) by its swap; the result's components are dropped. */
    static boolean swapResult(JsonObject recipe, Map<String, String> results) {
        if (!recipe.has("result") || !recipe.get("result").isJsonObject()) return false;
        JsonObject result = recipe.getAsJsonObject("result");
        if (!result.has("id") || !result.get("id").isJsonPrimitive()) return false;
        String to = results.get(result.get("id").getAsString());
        if (to == null) return false;
        result.addProperty("id", to);
        result.remove("components");
        return true;
    }

    private static void putTag(Map<String, Supplier<byte[]>> out, String kind, ResourceLocation tag, Set<String> ids) {
        JsonObject json = new JsonObject();
        json.addProperty("replace", false);
        JsonArray values = new JsonArray();
        for (String id : ids) {
            JsonObject v = new JsonObject();
            v.addProperty("id", id);
            v.addProperty("required", false);
            values.add(v);
        }
        json.add("values", values);
        byte[] bytes = GSON.toJson(json).getBytes(StandardCharsets.UTF_8);
        out.put("data/" + tag.getNamespace() + "/tags/" + kind + "/" + tag.getPath() + ".json", () -> bytes);
    }

    /** Tests: forget every declaration. */
    static synchronized void reset() {
        GROUPS.clear();
        RESULTS.clear();
    }
}
