package dev.modding.legacyconnector.v1_7_10.bridge;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import legacyconnector.v1_7_10.net.minecraft.item.crafting.FurnaceRecipes;
import dev.modding.legacyconnector.core.ModernSmelting;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Vanilla smelting results a legacy mod removed from {@code FurnaceRecipes.getSmeltingList()} leave the game, as removing them in 1.7.10
 * did: every vanilla cooking recipe (furnace, blast furnace, smoker, campfire: the variants of 1.7.10's one furnace) whose ingredient
 * takes a removed input is overridden in the generated pack, by a copy whose ingredient lists the inputs that remain, or by a disabled
 * recipe ({@code neoforge:conditions} false) when none remain. A vanilla input a mod gave another result (writing to the list for the
 * vanilla key) is cut out the same way, and each cooking recipe that took it gets a copy of its own type that smelts it to the mod's result.
 * A removal or change after the data packs loaded asks for a reload ({@link #changedSinceGenerate}).
 */
public final class VanillaSmeltingRemovals {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Recipes");
    private static final Gson GSON = new Gson();
    private static volatile String generated;

    private VanillaSmeltingRemovals() {}

    public static void generate(Map<String, Supplier<byte[]>> out) {
        Set<String> removed;
        List<FurnaceRecipes.ChangedVanilla> changed;
        try {
            removed = FurnaceRecipes.smelting().mcc$removedVanillaInputs();
            changed = FurnaceRecipes.smelting().mcc$changedVanilla();
        } catch (RuntimeException | LinkageError e) {
            LOG.debug("Removed vanilla smelting inputs could not be read: {}", e.toString());
            return;
        }
        generated = removed + "|" + changed;
        if (removed.isEmpty()) return;
        Map<String, JsonObject> files = overrides(ModernSmelting.cooking(), removed);
        List<Changed> results = new ArrayList<>();
        for (FurnaceRecipes.ChangedVanilla c : changed) results.add(new Changed(c.inputs(), c.result(), c.count(), c.experience()));
        files.putAll(changedResults(ModernSmelting.cooking(), results));
        for (var e : files.entrySet()) {
            byte[] bytes = GSON.toJson(e.getValue()).getBytes(StandardCharsets.UTF_8);
            out.put(e.getKey(), () -> bytes);
        }
        LOG.info("Legacy mods removed vanilla smelting of {}: {} cooking recipe(s) overridden", removed, files.size());
    }

    /** Whether the removed vanilla smelting inputs changed since the pack was generated. */
    public static boolean changedSinceGenerate() {
        String last = generated;
        if (last == null) return false;
        try {
            return !(FurnaceRecipes.smelting().mcc$removedVanillaInputs() + "|" + FurnaceRecipes.smelting().mcc$changedVanilla()).equals(last);
        } catch (RuntimeException | LinkageError e) {
            return false; // looked at again on the next check
        }
    }

    /** The pack files (path to recipe json) that take the {@code removed} item ids out of {@code recipes}. */
    static Map<String, JsonObject> overrides(List<ModernSmelting.Cooking> recipes, Set<String> removed) {
        Map<String, JsonObject> out = new LinkedHashMap<>();
        for (ModernSmelting.Cooking recipe : recipes) {
            if (recipe.inputs().stream().noneMatch(removed::contains)) continue;
            List<String> remaining = new ArrayList<>();
            for (String id : recipe.inputs()) if (!removed.contains(id) && !remaining.contains(id)) remaining.add(id);
            JsonObject json;
            if (remaining.isEmpty()) {
                json = disabled();
            } else {
                json = recipe.json().deepCopy();
                JsonArray ingredient = new JsonArray();
                for (String id : remaining) {
                    JsonObject item = new JsonObject();
                    item.addProperty("item", id);
                    ingredient.add(item);
                }
                json.add("ingredient", ingredient);
            }
            out.put("data/" + recipe.id().getNamespace() + "/recipes/" + recipe.id().getPath() + ".json", json);
        }
        return out;
    }

    /** Vanilla inputs a mod gave another result: modern input ids, the result's modern id and count, the experience. */
    record Changed(Set<String> inputs, String result, int count, float experience) {}

    /**
     * For each cooking recipe that took a changed input, a copy of the same type (furnace, blast furnace, smoker, campfire) taking those
     * inputs and making the mod's result. The files go under {@code legacyconnector}, beside the overridden originals.
     */
    static Map<String, JsonObject> changedResults(List<ModernSmelting.Cooking> recipes, List<Changed> changed) {
        Map<String, JsonObject> out = new LinkedHashMap<>();
        for (ModernSmelting.Cooking recipe : recipes) {
            int n = 0;
            for (Changed c : changed) {
                List<String> taken = new ArrayList<>();
                for (String id : recipe.inputs()) if (c.inputs().contains(id) && !taken.contains(id)) taken.add(id);
                if (taken.isEmpty()) continue;
                JsonObject json = recipe.json().deepCopy();
                json.remove("group");
                JsonArray ingredient = new JsonArray();
                for (String id : taken) {
                    JsonObject item = new JsonObject();
                    item.addProperty("item", id);
                    ingredient.add(item);
                }
                json.add("ingredient", ingredient);
                JsonObject result = new JsonObject();
                result.addProperty("id", c.result());
                if (c.count() != 1) result.addProperty("count", c.count());
                json.add("result", result);
                json.addProperty("experience", c.experience());
                String path = "vanilla_changed/" + recipe.id().getNamespace() + "/" + recipe.id().getPath() + (n++ == 0 ? "" : "_" + n);
                out.put("data/legacyconnector/recipes/" + path + ".json", json);
            }
        }
        return out;
    }

    private static JsonObject disabled() {
        JsonObject condition = new JsonObject();
        condition.addProperty("type", "neoforge:false");
        JsonArray conditions = new JsonArray();
        conditions.add(condition);
        JsonObject json = new JsonObject();
        json.add("neoforge:conditions", conditions);
        return json;
    }
}
