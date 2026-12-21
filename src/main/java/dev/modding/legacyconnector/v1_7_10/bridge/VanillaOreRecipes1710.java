package dev.modding.legacyconnector.v1_7_10.bridge;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import legacyconnector.v1_7_10.net.minecraftforge.oredict.OreDictionary;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.ServerPacksSource;
import dev.modding.legacyconnector.core.recipe.IngredientAlternatives;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Forge 1.7.10's {@code OreDictionary.initVanillaEntries}: Forge turned the vanilla crafting recipes into ore recipes, so an item a mod
 * registered as {@code dyeRed}, {@code stickWood}, {@code ingotIron}, ... worked in every vanilla recipe that took the vanilla one (a mod's
 * red dye dyed wool, #674). Recipes making one of Forge's excluded outputs were left alone. The generated pack does the same for the
 * legacy mods' registrations: a vanilla crafting ingredient naming one of those items also accepts the items legacy mods registered
 * under its ore name. Modern items in the matching {@code c:} tags keep their native behaviour; nothing changes when no legacy mod
 * registered such an item.
 */
public final class VanillaOreRecipes1710 {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Recipes");

    private VanillaOreRecipes1710() {}

    private static final String[] COLORS = {"black", "red", "green", "brown", "blue", "purple", "cyan", "light_gray", "gray", "pink", "lime",
            "yellow", "light_blue", "magenta", "orange", "white"};
    private static final String[] ORE_COLORS = {"Black", "Red", "Green", "Brown", "Blue", "Purple", "Cyan", "LightGray", "Gray", "Pink", "Lime",
            "Yellow", "LightBlue", "Magenta", "Orange", "White"};

    /** Modern vanilla item id to Forge 1.7.10's ore name for it (its {@code replacements}). */
    static final Map<String, String> ORE_OF = new LinkedHashMap<>();
    /** Forge 1.7.10's {@code exclusions}: recipes making these stayed vanilla recipes. */
    static final Set<String> EXCLUDED_OUTPUTS = Set.of("minecraft:lapis_block", "minecraft:cookie", "minecraft:stone_bricks",
            "minecraft:smooth_stone_slab", "minecraft:stone_slab", "minecraft:sandstone_slab", "minecraft:cobblestone_slab",
            "minecraft:brick_slab", "minecraft:stone_brick_slab", "minecraft:nether_brick_slab", "minecraft:quartz_slab",
            "minecraft:cobblestone_stairs", "minecraft:cobblestone_wall", "minecraft:oak_stairs", "minecraft:spruce_stairs",
            "minecraft:birch_stairs", "minecraft:jungle_stairs", "minecraft:acacia_stairs", "minecraft:dark_oak_stairs", "minecraft:glass_pane");

    static {
        ORE_OF.put("minecraft:stick", "stickWood");
        ORE_OF.put("minecraft:stone", "stone");
        ORE_OF.put("minecraft:cobblestone", "cobblestone");
        ORE_OF.put("minecraft:gold_ingot", "ingotGold");
        ORE_OF.put("minecraft:iron_ingot", "ingotIron");
        ORE_OF.put("minecraft:diamond", "gemDiamond");
        ORE_OF.put("minecraft:emerald", "gemEmerald");
        ORE_OF.put("minecraft:redstone", "dustRedstone");
        ORE_OF.put("minecraft:glowstone_dust", "dustGlowstone");
        ORE_OF.put("minecraft:glowstone", "glowstone");
        ORE_OF.put("minecraft:slime_ball", "slimeball");
        ORE_OF.put("minecraft:glass", "blockGlassColorless");
        for (int i = 0; i < 16; i++) {
            ORE_OF.put("minecraft:" + COLORS[i] + "_dye", "dye" + ORE_COLORS[i]);
            ORE_OF.put("minecraft:" + COLORS[i] + "_stained_glass", "blockGlass" + ORE_COLORS[i]);
            ORE_OF.put("minecraft:" + COLORS[i] + "_stained_glass_pane", "paneGlass" + ORE_COLORS[i]);
        }
        // 1.7.10's dyes 0, 3, 4 and 15 were the ink sac, cocoa beans, lapis and bone meal
        ORE_OF.put("minecraft:ink_sac", "dyeBlack");
        ORE_OF.put("minecraft:cocoa_beans", "dyeBrown");
        ORE_OF.put("minecraft:lapis_lazuli", "dyeBlue");
        ORE_OF.put("minecraft:bone_meal", "dyeWhite");
    }

    /** Writes the vanilla crafting recipes that take a legacy ore item into {@code out}, on top of what is already there for them. */
    public static void generate(Map<String, Supplier<byte[]>> out) {
        Map<String, List<JsonElement>> extra = legacyAlternatives();
        if (extra.isEmpty()) return;
        Gson gson = new Gson();
        List<String> changed = new ArrayList<>();
        try (var vanilla = ServerPacksSource.createVanillaPackSource()) {
            vanilla.listResources(PackType.SERVER_DATA, "minecraft", "recipe", (location, supplier) -> {
                String path = "data/minecraft/" + location.getPath();
                try {
                    Supplier<byte[]> already = out.get(path);
                    JsonObject recipe;
                    if (already != null) {
                        recipe = JsonParser.parseString(new String(already.get(), StandardCharsets.UTF_8)).getAsJsonObject();
                    } else {
                        try (var in = new InputStreamReader(supplier.get(), StandardCharsets.UTF_8)) {
                            recipe = JsonParser.parseReader(in).getAsJsonObject();
                        }
                    }
                    if (!rewrite(recipe, extra)) return;
                    byte[] bytes = gson.toJson(recipe).getBytes(StandardCharsets.UTF_8);
                    out.put(path, () -> bytes);
                    changed.add(location.getPath().substring("recipe/".length()).replace(".json", ""));
                } catch (java.io.IOException | RuntimeException e) {
                    LOG.warn("Could not read the vanilla recipe {}: {}", location, e.toString());
                }
            });
        }
        LOG.info("Legacy ore items {} join {} vanilla recipe(s), as Forge 1.7.10's ore recipes did", extra.keySet(), changed.size());
    }

    /** Per vanilla item id: the ingredients of the non-vanilla items legacy mods registered under its ore name. */
    static Map<String, List<JsonElement>> legacyAlternatives() {
        Map<String, List<ItemStack>> registered;
        try {
            registered = OreDictionary.mcc$registrations();
        } catch (RuntimeException | LinkageError e) {
            return Map.of();
        }
        Map<String, List<JsonElement>> out = new LinkedHashMap<>();
        for (var e : ORE_OF.entrySet()) {
            List<ItemStack> stacks = registered.get(e.getValue());
            if (stacks == null || stacks.isEmpty()) continue;
            List<JsonElement> alternatives = new ArrayList<>();
            Set<String> seen = new LinkedHashSet<>();
            for (ItemStack stack : new ArrayList<>(stacks)) {
                JsonElement j;
                try {
                    j = RecipeBridge.ingredient(stack);
                } catch (RuntimeException | LinkageError ex) {
                    continue;
                }
                if (j == null || isVanillaOnly(j) || !seen.add(j.toString())) continue;
                alternatives.add(j);
            }
            if (!alternatives.isEmpty()) out.put(e.getKey(), alternatives);
        }
        return out;
    }

    /** Whether the ingredient names only vanilla items (the vanilla registrations Forge made itself). */
    private static boolean isVanillaOnly(JsonElement j) {
        List<String> ids = new ArrayList<>();
        collectItems(j, ids);
        if (ids.isEmpty()) return false;
        for (String id : ids) if (!id.startsWith("minecraft:")) return false;
        return true;
    }

    private static void collectItems(JsonElement j, List<String> ids) {
        if (j.isJsonArray()) {
            for (JsonElement e : j.getAsJsonArray()) collectItems(e, ids);
        } else if (j.isJsonObject()) {
            JsonObject o = j.getAsJsonObject();
            if (o.has("type") && !o.has("item") && !o.has("items")) {
                ids.add("?"); // a custom ingredient: counts as not vanilla
                return;
            }
            if (o.has("item")) ids.add(o.get("item").getAsString());
            if (o.has("items")) {
                JsonElement items = o.get("items");
                if (items.isJsonArray()) for (JsonElement e : items.getAsJsonArray()) ids.add(e.getAsString());
                else ids.add(items.getAsString());
            }
            if (o.has("tag")) ids.add("#" + o.get("tag").getAsString());
        }
    }

    /** Widens the crafting recipe's ingredients in place; false when it is not a shaped/shapeless recipe, is excluded, or takes none. */
    static boolean rewrite(JsonObject recipe, Map<String, List<JsonElement>> extra) {
        if (!recipe.has("type") || !recipe.get("type").getAsString().startsWith("minecraft:crafting_sha")) return false;
        if ((recipe.has("conditions") || recipe.has("neoforge:conditions"))) return false; // disabled (a removal) or conditional: leave it
        if (recipe.has("result") && recipe.get("result").isJsonObject() && recipe.getAsJsonObject("result").has("id")
                && EXCLUDED_OUTPUTS.contains(recipe.getAsJsonObject("result").get("id").getAsString())) return false;
        boolean changed = false;
        if (recipe.has("key")) {
            JsonObject key = recipe.getAsJsonObject("key");
            for (String symbol : new ArrayList<>(key.keySet())) {
                JsonElement wider = widened(key.get(symbol), extra);
                if (wider != null) {
                    key.add(symbol, wider);
                    changed = true;
                }
            }
        }
        if (recipe.has("ingredients")) {
            JsonArray ingredients = recipe.getAsJsonArray("ingredients");
            for (int i = 0; i < ingredients.size(); i++) {
                JsonElement wider = widened(ingredients.get(i), extra);
                if (wider != null) {
                    ingredients.set(i, wider);
                    changed = true;
                }
            }
        }
        return changed;
    }

    private static JsonElement widened(JsonElement ingredient, Map<String, List<JsonElement>> extra) {
        List<JsonElement> parts = new ArrayList<>();
        if (ingredient.isJsonArray()) ingredient.getAsJsonArray().forEach(parts::add);
        else parts.add(ingredient);
        List<JsonElement> add = new ArrayList<>();
        for (JsonElement e : parts) {
            if (!e.isJsonObject() || !e.getAsJsonObject().has("item")) continue;
            List<JsonElement> more = extra.get(e.getAsJsonObject().get("item").getAsString());
            if (more != null) add.addAll(more);
        }
        if (add.isEmpty()) return null;
        List<JsonElement> all = new ArrayList<>(parts);
        all.addAll(add);
        return IngredientAlternatives.of(all);
    }
}
