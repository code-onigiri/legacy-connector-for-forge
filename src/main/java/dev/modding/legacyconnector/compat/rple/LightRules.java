package dev.modding.legacyconnector.compat.rple;

import com.google.gson.JsonObject;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.function.IntFunction;

/**
 * Turns colors per legacy block and metadata into Colorful Lighting's light files: per modern block one value, or a default and values for
 * block states. Knows blocks only by their names and property values, so it runs without the game.
 */
final class LightRules {
    /**
     * A modern block state a legacy metadata value stands for.
     *
     * @param own        the whole modern block belongs to the legacy block (a hosted mod block); otherwise it may have states the legacy block
     *                   never had (a furnace that is lit, where 1.7.10 had two blocks), and the rule names the state
     * @param lightProps the properties that change the state's light level
     */
    record Target(String block, boolean own, Map<String, String> props, Map<String, String> defaults, Set<String> lightProps) {}

    /** The states of a legacy block: one list per metadata value, or a single one when metadata means nothing to the block; null if unknown. */
    interface Lookup extends Function<String, List<List<Target>>> {}

    private static final class Rule {
        int whole = BlockColors.NONE;
        final Map<String, Integer> states = new LinkedHashMap<>();
    }

    private final Map<String, Rule> rules = new TreeMap<>();
    /** Legacy blocks that are not in the game. */
    final Set<String> missing = new HashSet<>();

    LightRules(Map<String, BlockColors> colors, Lookup lookup) {
        colors.forEach((id, c) -> {
            List<List<Target>> metas = lookup.apply(id);
            if (metas == null) missing.add(id);
            else add(c, metas);
        });
    }

    private void add(BlockColors colors, List<List<Target>> metas) {
        if (metas.size() == 1) {
            if (colors.base() != BlockColors.NONE) for (Target t : metas.get(0)) put(t.block(), "", colors.base());
            return;
        }
        Map<String, Map<Integer, Target>> byBlock = new LinkedHashMap<>();
        for (int meta = 0; meta < metas.size(); meta++) {
            for (Target t : metas.get(meta)) byBlock.computeIfAbsent(t.block(), k -> new TreeMap<>()).putIfAbsent(meta, t);
        }
        byBlock.forEach((block, states) -> addBlock(block, colors, states));
    }

    private void addBlock(String block, BlockColors colors, Map<Integer, Target> states) {
        Set<Integer> distinct = new HashSet<>();
        for (int meta : states.keySet()) distinct.add(colors.at(meta));
        if (distinct.size() == 1 && distinct.contains(BlockColors.NONE)) return;

        Map<String, String> fixed = new TreeMap<>();
        Set<String> varying = new HashSet<>();
        Target first = states.values().iterator().next();
        first.props().forEach((prop, value) -> {
            boolean same = states.values().stream().allMatch(t -> value.equals(t.props().get(prop)));
            if (!same) varying.add(prop);
            else if (!first.own() && (first.lightProps().contains(prop) || !value.equals(first.defaults().get(prop)))) fixed.put(prop, value);
        });

        int whole = distinct.size() == 1 ? distinct.iterator().next() : colors.base();
        if (whole != BlockColors.NONE) put(block, condition(fixed), whole);
        if (distinct.size() == 1) return;
        states.forEach((meta, t) -> {
            int color = colors.at(meta);
            if (color == whole || color == BlockColors.NONE) return;
            Map<String, String> props = new TreeMap<>(fixed);
            for (String prop : varying) props.put(prop, t.props().get(prop));
            put(block, condition(props), color);
        });
    }

    private static String condition(Map<String, String> props) {
        List<String> parts = new ArrayList<>();
        props.forEach((k, v) -> parts.add(k + "=" + v));
        return String.join(",", parts);
    }

    /** The first rule for a state stays: two legacy blocks can share a modern one. */
    private void put(String block, String condition, int color) {
        Rule rule = rules.computeIfAbsent(block, k -> new Rule());
        if (!condition.isEmpty()) rule.states.putIfAbsent(condition, color);
        else if (rule.whole == BlockColors.NONE) rule.whole = color;
    }

    Set<String> blocks() {
        return rules.keySet();
    }

    /** Writes the blocks not in {@code except}. */
    void write(JsonObject out, Set<String> except, IntFunction<String> value) {
        rules.forEach((block, rule) -> {
            if (except.contains(block)) return;
            if (rule.states.isEmpty()) {
                out.addProperty(block, value.apply(rule.whole));
                return;
            }
            JsonObject o = new JsonObject();
            if (rule.whole != BlockColors.NONE) o.addProperty("default", value.apply(rule.whole));
            JsonObject states = new JsonObject();
            rule.states.forEach((condition, color) -> states.addProperty(condition, value.apply(color)));
            o.add("states", states);
            out.add(block, o);
        });
    }

    /** The light a block gives off: the legacy color holds the level too, so the brightness is full (or none, for black). */
    static String emitter(int color) {
        return color == 0 ? "#000000;0" : rgb(color) + ";F";
    }

    /**
     * What a block lets through. Legacy translucency is 15 minus the light lost per channel; the filter caps each channel and takes the
     * smallest loss from all of them, which gives the same light behind one block at full light.
     */
    static String filter(int color) {
        int max = Math.max(color >> 8 & 15, Math.max(color >> 4 & 15, color & 15));
        return rgb(color) + ";" + Integer.toHexString(15 - max).toUpperCase(Locale.ROOT);
    }

    private static String rgb(int color) {
        return String.format(Locale.ROOT, "#%02X%02X%02X", (color >> 8 & 15) * 17, (color >> 4 & 15) * 17, (color & 15) * 17);
    }
}
