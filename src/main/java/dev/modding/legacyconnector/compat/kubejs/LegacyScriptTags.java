package dev.modding.legacyconnector.compat.kubejs;

import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.UnaryOperator;
import java.util.regex.Pattern;
import dev.modding.legacyconnector.core.LegacyConfig;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * KubeJS 2001 (Minecraft 1.20.1) scripts of a pack, hosted by the layer: their Forge tag literals in the {@code c:} spelling the data went to.
 *
 * <p>The loader moves every {@code forge:} tag of a legacy jar's data to its NeoForge convention name ({@code forge:pollen} becomes {@code c:pollen},
 * {@code forge:ingots/iron} stays {@code c:ingots/iron}, a few paths are renamed). A pack script written for 1.20.1 that reads a recipe's JSON and compares
 * the tag with {@code "forge:pollen"} then never matches. The script's text is translated in memory as it is read (like a mod jar at load; the file on
 * disk is never written): a string literal that is exactly {@code "#forge:x"}, or exactly {@code "forge:x"} where {@code x} is not one of Forge's own
 * non-tag ids ({@code forge:nbt}, {@code forge:mod_loaded}, {@code forge:conditional}...), becomes the tag name the data converter gives it (the same
 * table, through {@code ConventionTags1201}). A counted ingredient ({@code "4x #forge:x"}) keeps its count. A literal that only begins a tag ({@code "#forge:ingots/" + metal}) or names a Forge id is left alone and
 * logged. Every rewrite is logged once with its file and line. Off with {@code compat.kubejs.legacyScriptTags = false}.
 *
 * <p>{@link #translate} is the hook: call it with a script's location and its source lines once they are read.
 */
public final class LegacyScriptTags {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/KubeJS scripts");

    /** Forge 1.20.1's own ids under {@code forge:} that are not tags (types, conditions, loaders, ingredients, fluids, attributes): never rewritten. */
    static final Set<String> FORGE_IDS = Set.of(
            "conditional", "mod_loaded", "item_exists", "tag_empty", "not", "and", "or", "true", "false",
            "nbt", "partial_nbt", "compound", "difference", "intersection", "empty",
            "bucket", "milk", "flowing_milk", "fluid_container",
            "obj", "composite", "multi-layer", "item-layers", "separate-transforms", "elements",
            "can_tool_perform_action", "loot_table_id",
            "add_features", "remove_features", "add_spawns", "remove_spawns", "add_spawn_costs", "remove_spawn_costs", "add_carvers", "remove_carvers", "none",
            "step_height_addition", "entity_gravity", "swim_speed", "block_reach", "entity_reach", "reach_distance", "attack_range", "nametag_distance");

    private static final Pattern TAG_PATH = Pattern.compile("[a-z0-9_.\\-]+(/[a-z0-9_.\\-]+)*");
    private static final Pattern COUNTED = Pattern.compile("(\\d+x\\s+)(#forge:.*)");
    private static final Set<String> LOGGED = ConcurrentHashMap.newKeySet();

    private LegacyScriptTags() {
    }

    /** Whether the translation is on (the config key; default on). */
    public static boolean enabled() {
        return LegacyConfig.compat("kubejs.legacyScriptTags", true);
    }

    /** Translates a 1.20.1 script's source lines in place; {@code location} names the script in the log. Returns the literals rewritten. */
    public static int translate(String location, String[] lines) {
        if (lines == null || !enabled()) return 0;
        return translate(location, lines, LegacyScriptTags::mapTag);
    }

    private static String mapTag(String forgeId) {
        net.minecraft.resources.ResourceLocation r = net.minecraft.resources.ResourceLocation.tryParse(forgeId);
        if (r == null) return null;
        return r.toString();
    }

    /** The scanner: string literals outside comments, across lines (block comments and multi-line template literals carry over). */
    static int translate(String location, String[] lines, UnaryOperator<String> map) {
        int rewritten = 0;
        boolean inBlockComment = false;
        char openTemplate = 0;
        for (int li = 0; li < lines.length; li++) {
            String line = lines[li];
            if (line == null || (line.indexOf("forge:") < 0 && line.indexOf("/*") < 0 && line.indexOf('`') < 0 && !inBlockComment && openTemplate == 0)) continue;
            StringBuilder out = null;
            int i = 0;
            int copied = 0;
            int n = line.length();
            while (i < n) {
                char ch = line.charAt(i);
                if (inBlockComment) {
                    int end = line.indexOf("*/", i);
                    if (end < 0) {
                        i = n;
                        break;
                    }
                    inBlockComment = false;
                    i = end + 2;
                    continue;
                }
                if (openTemplate != 0) {
                    // the rest of a template literal begun on an earlier line: skipped, never rewritten
                    int end = closing(line, i, openTemplate);
                    if (end < 0) {
                        i = n;
                        break;
                    }
                    openTemplate = 0;
                    i = end + 1;
                    continue;
                }
                if (ch == '/' && i + 1 < n && line.charAt(i + 1) == '/') break;
                if (ch == '/' && i + 1 < n && line.charAt(i + 1) == '*') {
                    inBlockComment = true;
                    i += 2;
                    continue;
                }
                if (ch == '"' || ch == '\'' || ch == '`') {
                    int end = closing(line, i + 1, ch);
                    if (end < 0) {
                        if (ch == '`') openTemplate = '`';
                        break;
                    }
                    String body = line.substring(i + 1, end);
                    String replacement = literal(location, li + 1, body, ch == '`', map);
                    if (replacement != null) {
                        if (out == null) out = new StringBuilder(n + 8);
                        out.append(line, copied, i + 1).append(replacement);
                        copied = end;
                        rewritten++;
                    }
                    i = end + 1;
                    continue;
                }
                i++;
            }
            if (out != null) {
                out.append(line, copied, n);
                lines[li] = out.toString();
            }
        }
        return rewritten;
    }

    /** The index of the quote closing a literal begun before {@code from}, or -1 (escapes skipped). */
    private static int closing(String line, int from, char quote) {
        for (int i = from; i < line.length(); i++) {
            char c = line.charAt(i);
            if (c == '\\') {
                i++;
                continue;
            }
            if (c == quote) return i;
        }
        return -1;
    }

    /** The new text of a literal's body, or null to keep it. */
    private static String literal(String location, int line, String body, boolean template, UnaryOperator<String> map) {
        int at = body.indexOf("forge:");
        if (at < 0) return null;
        // KubeJS's counted ingredient string ("4x #forge:dusts/lead"): the count stays, the tag after it is read as a whole tag literal
        java.util.regex.Matcher counted = COUNTED.matcher(body);
        if (!template && counted.matches()) {
            String tag = literal(location, line, counted.group(2), false, map);
            return tag == null ? null : counted.group(1) + tag;
        }
        boolean hash = body.startsWith("#forge:");
        if (template || !(hash || body.startsWith("forge:"))) {
            log(location, line, "left alone (not a whole tag literal): '" + body + "'");
            return null;
        }
        String path = body.substring(hash ? 7 : 6);
        if (!TAG_PATH.matcher(path).matches()) {
            log(location, line, "left alone (not a whole tag name): '" + body + "'");
            return null;
        }
        if (!hash && FORGE_IDS.contains(path)) {
            log(location, line, "left alone (a Forge id, not a tag): '" + body + "'");
            return null;
        }
        String mapped = map.apply("forge:" + path);
        if (mapped == null || mapped.equals("forge:" + path)) return null;
        String result = (hash ? "#" : "") + mapped;
        log(location, line, "'" + body + "' -> '" + result + "'");
        return result;
    }

    private static void log(String location, int line, String what) {
        if (LOGGED.add(location + ":" + line + ":" + what)) LOG.info("{}:{}: Forge tag literal {}", location, line, what);
    }
}
