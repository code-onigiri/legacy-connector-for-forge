package dev.modding.legacyconnector.compat.kubejs;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import dev.modding.legacyconnector.core.scripts.ScriptRecipeJson;

/**
 * What one run of the translated scripts asked for: recipes to add (with their {@code legacyconnector:scripts/...} paths), recipes to
 * remove, item tag edits and furnace fuels. The KubeJS plugin applies them in the recipe, tag and data events; tests read them directly.
 * Also counts the calls by kind and lists what could not be resolved, for the log and the corpus report.
 */
public final class ZenChanges {
    /** A recipe a script added: where it came from and its JSON. */
    public record Recipe(String file, String path, JsonObject json) {}

    public final Map<String, Recipe> recipes = new LinkedHashMap<>();
    public ScriptRecipeJson.Removals removals = ScriptRecipeJson.Removals.empty();
    /** Item tag id to entries added ({@code mod:item} or {@code #tag}). */
    public final Map<String, Set<String>> tagAdds = new LinkedHashMap<>();
    public final Map<String, Set<String>> tagRemoves = new LinkedHashMap<>();
    /** Modern item id ({@code #tag} for an ore entry's tag) to burn time in ticks; 0 removes the fuel value. */
    public final Map<String, Integer> fuels = new LinkedHashMap<>();

    /**
     * A language entry ({@code game.setLocalization}): {@code lang} null for the language in use (CraftTweaker wrote the loaded language
     * table), else only that language ({@code en_us}).
     */
    public record Lang(String lang, String key, String value) {}

    public final List<Lang> languages = new ArrayList<>();

    /**
     * A tooltip change ({@code addTooltip}, {@code addShiftTooltip}, {@code removeTooltip}, {@code clearTooltip}): the stacks it applies
     * to (an ingredient JSON: the item, its data tag), the call, its text and the second argument (the shift hint; "leaveName").
     */
    public record Tooltip(com.google.gson.JsonElement ingredient, String kind, String text, String info) {}

    /** An item property a script set ({@code maxStackSize}, {@code maxDamage}, {@code displayName}): applied at startup. */
    public record Property(String version, String name, int meta, String property, Object value) {}

    /** A loot change: the tables, then clear / remove items / add a drop. */
    public record Loot(List<String> tables, boolean clear, List<String> remove, String addItem, int min, int max, float chance) {}

    public final List<Tooltip> tooltips = new ArrayList<>();
    /**
     * A script function a file handed over ({@code kind}: recipe, action, transform, transformNew, condition, tooltip, drop), kept to be
     * called from its native hook (compat/kubejs/ZenFunctions); {@code scope} is the file's scope.
     */
    public record Handed(String kind, dev.latvian.mods.rhino.Function function, String version, String path, boolean ignoreBracketErrors,
                         dev.latvian.mods.rhino.Scriptable scope) {}

    /** The functions the run handed over, by their {@code core/scripts/ScriptFunctions} key. */
    public final Map<String, Handed> functions = new LinkedHashMap<>();
    public final List<Property> properties = new ArrayList<>();
    /**
     * A block or fluid property set on a block or fluid the layer hosts ({@code kind}: block, fluid; {@code name}: the item or liquid name),
     * set on the legacy object by core/scripts/ScriptLegacyProperties.
     */
    public record LegacyProperty(String kind, String version, String name, String property, Object value) {}

    public final List<LegacyProperty> legacyProperties = new ArrayList<>();
    /** Legacy loot changes as the scripts named them (items still script names, resolved when the modifier is written). */
    public final List<Loot> loot = new ArrayList<>();

    /**
     * An entity drop change: {@code kind} {@code clear}, {@code remove} ({@code item}), {@code add} or {@code addPlayer} ({@code item},
     * {@code min}..{@code max}, {@code chance} 0..1); ids are modern.
     */
    public record Drop(String entity, String kind, String item, int min, int max, float chance) {}

    public final List<Drop> drops = new ArrayList<>();

    /** Calls by kind ({@code recipes.addShaped}, {@code oreDict.add}, {@code mods.x.Y.method}, ...). */
    public final Map<String, Integer> calls = new TreeMap<>();
    /** Members and calls nothing answered, by name ({@code mods.x.Y.method}, {@code IItemStack.someMember}). */
    public final Map<String, Integer> unresolved = new TreeMap<>();
    /** Statements the translator or the runtime could not express, as {@code file:line: text}. */
    public final List<String> unsupported = new ArrayList<>();
    /** Things a call did that the modern recipe cannot hold (recipe functions, NBT on results, ...), by kind. */
    public final Map<String, Integer> losses = new TreeMap<>();
    /** Script errors, as {@code file: message}. */
    public final List<String> errors = new ArrayList<>();
    /** Files run, files skipped (with the reason). */
    public final List<String> ran = new ArrayList<>();
    public final Map<String, String> skipped = new LinkedHashMap<>();

    void tagAdd(String tag, String entry) {
        tagAdds.computeIfAbsent(tag, k -> new LinkedHashSet<>()).add(entry);
    }

    void tagRemove(String tag, String entry) {
        tagRemoves.computeIfAbsent(tag, k -> new LinkedHashSet<>()).add(entry);
    }

    void count(String kind) {
        calls.merge(kind, 1, Integer::sum);
    }

    void unresolved(String what) {
        unresolved.merge(what, 1, Integer::sum);
    }

    void loss(String what) {
        losses.merge(what, 1, Integer::sum);
    }

    /** The loot changes as {@code legacyconnector:script_loot} global loot modifiers, one per change, in script order. */
    public Map<String, JsonObject> lootModifiers() {
        Map<String, JsonObject> out = new java.util.LinkedHashMap<>();
        int n = 0;
        for (Loot l : loot) {
            JsonObject j = new JsonObject();
            j.addProperty("type", "legacyconnector:script_loot");
            j.add("conditions", new JsonArray());
            JsonArray tables = new JsonArray();
            l.tables().forEach(tables::add);
            j.add("tables", tables);
            if (l.clear()) j.addProperty("clear", true);
            if (!l.remove().isEmpty()) {
                JsonArray remove = new JsonArray();
                l.remove().forEach(remove::add);
                j.add("remove", remove);
            }
            if (l.addItem() != null) {
                JsonObject drop = new JsonObject();
                drop.addProperty("item", l.addItem());
                drop.addProperty("min", l.min());
                drop.addProperty("max", l.max());
                drop.addProperty("chance", l.chance());
                JsonArray add = new JsonArray();
                add.add(drop);
                j.add("add", add);
            }
            out.put("scripts/" + n++, j);
        }
        return out;
    }

    /** The tooltip changes as the table the server sends to clients. */
    public List<dev.modding.legacyconnector.core.scripts.ScriptTooltips.Entry> tooltipEntries() {
        List<dev.modding.legacyconnector.core.scripts.ScriptTooltips.Entry> out = new ArrayList<>();
        for (Tooltip t : tooltips)
            out.add(new dev.modding.legacyconnector.core.scripts.ScriptTooltips.Entry(t.ingredient().toString(), t.kind(), t.text(), t.info()));
        return out;
    }

    /** The entity drop changes for the living-drops listener. */
    public List<dev.modding.legacyconnector.core.scripts.ScriptEntityDrops.Change> dropChanges() {
        List<dev.modding.legacyconnector.core.scripts.ScriptEntityDrops.Change> out = new ArrayList<>();
        for (Drop d : drops)
            out.add(new dev.modding.legacyconnector.core.scripts.ScriptEntityDrops.Change(d.entity(), d.kind(), d.item(), d.min(), d.max(), d.chance()));
        return out;
    }

    /** One line for the log. */
    public String summary() {
        ScriptRecipeJson.Removals r = removals;
        int removed = r.outputsCrafting().size() + r.outputsSmelting().size() + r.inputsSmelting().size() + r.ids().size()
                + r.modsCrafting().size() + r.filtered().size() + r.exact().size() + (r.allCrafting() ? 1 : 0);
        int tags = tagAdds.values().stream().mapToInt(Set::size).sum() + tagRemoves.values().stream().mapToInt(Set::size).sum();
        return ran.size() + " file(s) run, " + skipped.size() + " skipped, " + recipes.size() + " recipe(s) added, " + removed
                + " removal(s), " + tags + " tag change(s), " + fuels.size() + " fuel(s), " + tooltips.size() + " tooltip change(s), " + languages.size() + " language entr(ies), "
                + properties.size() + " item propert(ies), " + loot.size() + " loot change(s), " + drops.size() + " entity drop change(s), " + functions.size()
                + " script function(s), " + unresolved.size() + " unresolved member(s), "
                + unsupported.size() + " unsupported statement(s), " + errors.size() + " error(s)";
    }
}
