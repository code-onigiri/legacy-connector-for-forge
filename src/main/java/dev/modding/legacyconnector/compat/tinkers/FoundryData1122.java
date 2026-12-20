package dev.modding.legacyconnector.compat.tinkers;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Compat label: Tinkers' Construct 1.12.2 (mod id {@code tconstruct}) add-on registrations to a native 1.21.1 Tinkers (Modern Foundry,
 * Neo Tinkers'). Pure data helpers with no game classes, unit tested. Document shapes follow the native jars (see {@link FoundryData1710},
 * which also supplies the shared recipe shapes and the namespace {@link FoundryData1710#NS}).
 *
 * <p>Stat scales were fitted on the materials both versions have (1.12.2 head stats against the native ones): wood 35/2.0/2.0 to 60/2.0/0.0,
 * stone 120/4.0/2.9 to 130/4.0/1.0, iron 204/6.0/4.0 to 250/6.0/2.0, cobalt 780/12.0/4.1 to 800/6.5/2.25, manyullyn 820/7.02/8.72 to
 * 1250/6.5/3.5 (durability, mining speed, attack). They are an approximation, not an exact match.
 */
public final class FoundryData1122 {
    private FoundryData1122() {}

    private static final String[] TIERS = {"wood", "stone", "iron", "diamond", "netherite"};
    /** 1.12.2 smeltery units: an ingot is 144. */
    public static final int INGOT = 144;
    /** The hottest a generated melting recipe asks for: the native smeltery's blazing blood fuel reaches 1500. */
    public static final int MAX_TEMPERATURE = 1450;

    /** 1.12.2 trait names whose native modifier has another name (same idea). */
    private static final Map<String, String> TRAIT_ALIASES = Map.of("cheapskate", "cheap");

    public record Head(int durability, float miningSpeed, float attack, int harvestLevel) {}
    public record Handle(float modifier, int durability) {}
    public record Bow(float drawSpeed, float range, float bonusDamage) {}
    /** A 1.12.2 material's stats; any part may be null (the material has no stats of that type). */
    public record Stats(Head head, Handle handle, boolean extra, Bow bow, boolean bowString) {}
    /** One trait on a material: {@code name} without the level suffix ({@code magnetic} of {@code magnetic2}). */
    public record Trait(String name, int level) {}

    // ---- names -------------------------------------------------------------------------------------------------------------------

    /** A resource path from a 1.12.2 identifier ({@code dark_matter}, {@code Tiberium}, {@code spectre.ingot}). */
    public static String path(String identifier) {
        if (identifier == null) return "";
        String s = identifier.replaceAll("([a-z0-9])([A-Z])", "$1_$2").toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9_]+", "_");
        return s.replaceAll("^_+|_+$", "");
    }

    /**
     * The native modifier a 1.12.2 trait becomes: the native one of the same snake name (or {@link #TRAIT_ALIASES}), else the stand-in's
     * modifier of that name when {@code standIn} is not null, else null (the trait is left out).
     */
    public static String traitModifier(String traitName, Set<String> nativeModifiers, String standIn) {
        String snake = path(traitName);
        if (snake.isEmpty()) return null;
        String alias = TRAIT_ALIASES.getOrDefault(snake, snake);
        if (nativeModifiers.contains(alias)) return FoundryData1710.NS + ":" + alias;
        if (nativeModifiers.contains(snake)) return FoundryData1710.NS + ":" + snake;
        return standIn == null ? null : standIn + ":" + snake;
    }

    /** The name and level of a trait identifier when the trait does not say them itself: a trailing number is the level ({@code crude2}). */
    public static Trait splitLevel(String identifier) {
        if (identifier == null) return new Trait("", 1);
        int i = identifier.length();
        while (i > 0 && Character.isDigit(identifier.charAt(i - 1))) i--;
        if (i == identifier.length() || i == 0) return new Trait(identifier, 1);
        return new Trait(identifier.substring(0, i), Math.max(1, Math.min(10, Integer.parseInt(identifier.substring(i)))));
    }

    // ---- stats -------------------------------------------------------------------------------------------------------------------

    public static int tier(int harvestLevel) {
        return Math.max(0, Math.min(TIERS.length - 1, harvestLevel));
    }

    /** 1.12.2 head attack to the native melee attack (iron 4.0 to 2.0; above 4.0 the native scale grows slower). */
    public static float attack(float legacy) {
        float a = legacy - 2f;
        if (a <= 0) return 0f;
        return round(a <= 2f ? a : 2f + (a - 2f) * 0.4f);
    }

    /** 1.12.2 mining speed to the native one (the same up to 6.0, the native scale grows slower above). */
    public static float miningSpeed(float legacy) {
        float s = legacy <= 6f ? legacy : 6f + (legacy - 6f) * 0.1f;
        return Math.max(0.5f, round(s));
    }

    /** A 1.12.2 handle (durability multiplier and flat bonus) to the native handle's durability percentage. */
    public static float handleDurability(Handle h) {
        float d = (h.modifier() - 1f) * 0.5f + h.durability() / 500f;
        return round(Math.max(-0.5f, Math.min(0.5f, d)));
    }

    private static float round(float v) {
        return Math.round(v * 20f) / 20f;
    }

    public static JsonObject definition(int harvestLevel, boolean craftable) {
        JsonObject o = new JsonObject();
        o.addProperty("craftable", craftable);
        o.addProperty("hidden", false);
        o.addProperty("sortOrder", 0);
        o.addProperty("tier", tier(harvestLevel));
        return o;
    }

    /** The native stats document ({@code {"stats": {...}}}) or null when the material has no stats the native mod can use. */
    public static JsonObject stats(Stats s) {
        String ns = FoundryData1710.NS + ":";
        JsonObject stats = new JsonObject();
        float attack = 0f;
        int durability = 1;
        if (s.head() != null) {
            Head h = s.head();
            durability = Math.max(1, h.durability());
            attack = attack(h.attack());
            JsonObject head = new JsonObject();
            head.addProperty("durability", durability);
            head.addProperty("melee_attack", attack);
            head.addProperty("mining_speed", miningSpeed(h.miningSpeed()));
            head.addProperty("mining_tier", "minecraft:" + TIERS[tier(h.harvestLevel())]);
            stats.add(ns + "head", head);
        }
        if (s.handle() != null) {
            float d = handleDurability(s.handle());
            JsonObject handle = new JsonObject();
            handle.addProperty("durability", d);
            handle.addProperty("melee_damage", 0f);
            handle.addProperty("melee_speed", 0f);
            handle.addProperty("mining_speed", 0f);
            stats.add(ns + "handle", handle);
            if (s.head() != null) {
                // a guard part (swords): the native materials give it the head's attack and the handle's durability
                JsonObject grip = new JsonObject();
                grip.addProperty("accuracy", 0f);
                grip.addProperty("durability", d);
                grip.addProperty("melee_damage", attack);
                stats.add(ns + "grip", grip);
            }
        }
        if (s.extra()) stats.add(ns + "binding", new JsonObject());
        if (s.bow() != null) {
            Bow b = s.bow();
            JsonObject limb = new JsonObject();
            limb.addProperty("accuracy", 0f);
            limb.addProperty("draw_speed", round(Math.max(-0.5f, Math.min(0.5f, (b.drawSpeed() - 1f) * 0.5f))));
            limb.addProperty("durability", durability);
            limb.addProperty("velocity", round(Math.max(-0.5f, Math.min(0.5f, (b.range() - 1f) * 0.5f))));
            stats.add(ns + "limb", limb);
        }
        if (s.bowString()) stats.add(ns + "bowstring", new JsonObject());
        if (stats.size() == 0) return null;
        JsonObject wrapped = new JsonObject();
        wrapped.add("stats", stats);
        return wrapped;
    }

    /** The native stat type of a 1.12.2 stat identifier, or null. */
    public static String statType(String legacy) {
        return switch (legacy == null ? "" : legacy) {
            case "head" -> FoundryData1710.NS + ":head";
            case "handle" -> FoundryData1710.NS + ":handle";
            case "extra" -> FoundryData1710.NS + ":binding";
            case "bow" -> FoundryData1710.NS + ":limb";
            case "bowstring" -> FoundryData1710.NS + ":bowstring";
            default -> null;
        };
    }

    /** The traits document from modifier ids and levels; null when there are none. {@code perStat} keys are native stat types. */
    public static JsonObject traits(Map<String, Integer> defaults, Map<String, Map<String, Integer>> perStat) {
        JsonObject o = new JsonObject();
        if (!defaults.isEmpty()) o.add("default", entries(defaults));
        JsonObject stats = new JsonObject();
        perStat.forEach((stat, mods) -> {
            if (!mods.isEmpty()) stats.add(stat, entries(mods));
        });
        if (stats.size() > 0) o.add("perStat", stats);
        return o.size() == 0 ? null : o;
    }

    private static JsonArray entries(Map<String, Integer> mods) {
        JsonArray a = new JsonArray();
        mods.forEach((name, level) -> {
            JsonObject e = new JsonObject();
            e.addProperty("level", Math.max(1, level));
            e.addProperty("name", name);
            a.add(e);
        });
        return a;
    }

    /** Merges a trait into a modifier-to-level map: the same modifier twice keeps the higher level. */
    public static void addTrait(Map<String, Integer> into, String modifier, int level) {
        into.merge(modifier, Math.max(1, level), Math::max);
    }

    // ---- material items ----------------------------------------------------------------------------------------------------------

    /**
     * A 1.12.2 {@code RecipeMatch} ({@code amountNeeded} items worth {@code amountMatched} material units, an ingot is 144) to the native
     * {@code needed} and {@code value} (whole parts of one material unit): the fraction reduced, {@code {needed, value}}; null when the
     * items are worth nothing or the fraction needs more than 64 items.
     */
    public static int[] materialValue(int amountNeeded, int amountMatched) {
        if (amountNeeded <= 0 || amountMatched <= 0) return null;
        long num = amountMatched, den = (long) INGOT * amountNeeded;
        long g = gcd(num, den);
        num /= g;
        den /= g;
        if (den > 64 || num > 64) return null;
        return new int[] {(int) den, (int) num};
    }

    private static long gcd(long a, long b) {
        while (b != 0) {
            long t = a % b;
            a = b;
            b = t;
        }
        return a;
    }

    public static JsonObject materialRecipe(String recipeId, JsonObject ingredient, String materialId, int[] neededValue) {
        JsonObject o = typed("material", recipeId);
        o.add("ingredient", ingredient);
        o.addProperty("material", materialId);
        o.addProperty("needed", neededValue[0]);
        o.addProperty("value", neededValue[1]);
        return o;
    }

    public static JsonObject item(String id) {
        JsonObject o = new JsonObject();
        o.addProperty("item", id);
        return o;
    }

    public static JsonObject tag(String tag) {
        JsonObject o = new JsonObject();
        o.addProperty("tag", tag);
        return o;
    }

    // ---- smeltery ----------------------------------------------------------------------------------------------------------------

    public static int temperature(int legacy) {
        return Math.max(1, Math.min(MAX_TEMPERATURE, legacy));
    }

    /** The data condition that a tag holds something ({@code <library>:tag_filled}), so a recipe for an empty tag is not loaded. */
    public static JsonArray tagFilled(String library, String tag) {
        JsonObject c = new JsonObject();
        c.addProperty("type", library + ":tag_filled");
        c.addProperty("tag", tag);
        JsonArray a = new JsonArray();
        a.add(c);
        return a;
    }

    /** Melting an ingredient ({@code item} or {@code tag} object); {@code legacyAmount} in 1.12.2 units. */
    public static JsonObject melting(String recipeId, JsonObject ingredient, String fluidId, int legacyAmount, int legacyTemperature) {
        int amount = FoundryData1710.amount(legacyAmount);
        int temperature = temperature(legacyTemperature);
        JsonObject o = typed("melting", recipeId);
        o.add("ingredient", ingredient);
        o.add("result", fluid(fluidId, amount));
        o.addProperty("temperature", temperature);
        o.addProperty("time", FoundryData1710.meltTime(temperature, amount));
        return o;
    }

    /** A casting table or basin recipe with a result item or tag object; {@code cast} may be null. */
    public static JsonObject casting(String recipeId, boolean basin, JsonObject cast, boolean consumeCast, String fluidId, int legacyAmount,
                                     JsonObject result, int coolTime) {
        JsonObject o = typed(basin ? "casting_basin" : "casting_table", recipeId);
        if (cast != null) {
            o.add("cast", cast);
            if (consumeCast) o.addProperty("cast_consumed", true);
        }
        o.addProperty("cooling_time", Math.max(1, coolTime));
        o.add("fluid", fluid(fluidId, FoundryData1710.amount(legacyAmount)));
        o.add("result", result);
        return o;
    }

    /**
     * The ore dictionary shapes a 1.12.2 material integration melts and casts (its ore suffix): ore name prefix, the common tag folder, the
     * 1.12.2 amount, and the cast ({@code ingot}, {@code nugget}; null for the basin, absent for no casting).
     */
    public record Shape(String orePrefix, String tagFolder, int legacyAmount, String cast, boolean castable) {}

    public static final List<Shape> SHAPES = List.of(
            new Shape("ingot", "ingots", 144, "ingot", true),
            new Shape("nugget", "nuggets", 16, "nugget", true),
            new Shape("block", "storage_blocks", 1296, null, true),
            new Shape("ore", "ores", 288, null, false),
            new Shape("dust", "dusts", 144, null, false));

    /** {@code c:<folder>/<snake suffix>} for an ore suffix ({@code DarkMatter} to {@code c:ingots/dark_matter}). */
    public static String commonTag(Shape shape, String oreSuffix) {
        return "c:" + shape.tagFolder() + "/" + path(oreSuffix);
    }

    public static JsonObject entityMelting(String recipeId, String entityId, String fluidId, int legacyAmount) {
        JsonObject o = typed("entity_melting", recipeId);
        o.addProperty("damage", 2);
        JsonObject entity = new JsonObject();
        entity.addProperty("type", entityId);
        o.add("entity", entity);
        o.add("result", fluid(fluidId, FoundryData1710.amount(legacyAmount)));
        return o;
    }

    /** A smeltery fuel; {@code duration} is the 1.12.2 burn time of one 50 mB portion. */
    public static JsonObject fuel(String recipeId, String fluidId, int duration, int legacyTemperature) {
        JsonObject o = typed("melting_fuel", recipeId);
        o.addProperty("duration", Math.max(1, duration));
        o.add("fluid", fluid(fluidId, 50));
        o.addProperty("rate", 10);
        o.addProperty("temperature", Math.max(300, Math.min(1500, legacyTemperature)));
        return o;
    }

    /** Client render info of a material: its 1.12.2 text colour on the native metal sprites. */
    public static JsonObject renderInfo(int rgb) {
        JsonObject o = new JsonObject();
        o.addProperty("color", String.format(Locale.ROOT, "FF%06X", rgb & 0xFFFFFF));
        JsonArray fallbacks = new JsonArray();
        fallbacks.add("metal");
        o.add("fallbacks", fallbacks);
        return o;
    }

    /** Ore names that hold the same stacks as {@code stacks}: the first by preference of the common prefixes, else the first found. */
    public static String pickOreName(List<String> candidates) {
        if (candidates.isEmpty()) return null;
        for (String prefix : List.of("ingot", "gem", "nugget", "block", "dust")) {
            for (String c : candidates) if (c.startsWith(prefix) && c.length() > prefix.length() && Character.isUpperCase(c.charAt(prefix.length()))) return c;
        }
        return candidates.get(0);
    }

    /** Groups ore names by a key of their stacks, so a frozen copy of an ore list ({@code RecipeMatch.Oredict}) finds its name. */
    public static Map<String, List<String>> oreIndex(Map<String, List<String>> stacksByName) {
        Map<String, List<String>> index = new LinkedHashMap<>();
        stacksByName.forEach((name, stacks) -> {
            if (stacks.isEmpty()) return;
            List<String> sorted = new ArrayList<>(stacks);
            sorted.sort(null);
            index.computeIfAbsent(String.join(",", sorted), k -> new ArrayList<>()).add(name);
        });
        return index;
    }

    // ---- shared ------------------------------------------------------------------------------------------------------------------

    private static JsonObject typed(String type, String recipeId) {
        JsonObject o = new JsonObject();
        o.addProperty("type", FoundryData1710.NS + ":" + type);
        o.addProperty("id", recipeId);
        return o;
    }

    private static JsonObject fluid(String fluidId, int amount) {
        JsonObject o = new JsonObject();
        o.addProperty("amount", amount);
        o.addProperty("fluid", fluidId);
        return o;
    }
}
