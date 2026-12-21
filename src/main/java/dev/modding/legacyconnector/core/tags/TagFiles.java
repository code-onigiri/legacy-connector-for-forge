package dev.modding.legacyconnector.core.tags;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Supplier;

/**
 * Writes tag files into the generated data pack, <em>adding</em> to a file another writer already put there instead of replacing it
 * (the ore dictionary tags, the tool tags and these common tags all land in the same {@code c:} files). Entries are optional
 * ({@code required: false}) unless every writer asked for them to be required.
 */
public final class TagFiles {
    private TagFiles() {}

    /**
     * Adds {@code ids} (item/block/entity/fluid ids, or {@code #tag} references) to {@code data/<ns>/tags/<kind>/<path>.json}.
     *
     * An empty {@code ids} makes sure the (empty) file exists.
     *
     * @param kind the tag directory: {@code item}, {@code block}, {@code entity_type}, {@code fluid}
     * @param tag  the tag id, {@code namespace:path}
     */
    public static String normalizeKind(String kind) {
        if (kind == null) return "items";
        return switch (kind) {
            case "item" -> "items";
            case "block" -> "blocks";
            case "fluid" -> "fluids";
            case "entity_type" -> "entity_types";
            case "game_event" -> "game_events";
            default -> kind;
        };
    }

    public static void add(Map<String, Supplier<byte[]>> out, String kind, String tag, Collection<String> ids) {
        kind = normalizeKind(kind);
        int colon = tag.indexOf(':');
        String ns = colon < 0 ? "minecraft" : tag.substring(0, colon);
        String path = colon < 0 ? tag : tag.substring(colon + 1);
        String file = "data/" + ns + "/tags/" + kind + "/" + path + ".json";
        Supplier<byte[]> existing = out.get(file);
        Map<String, Boolean> values = new LinkedHashMap<>();
        boolean replace = false;
        if (existing != null) {
            try {
                JsonObject old = JsonParser.parseString(new String(existing.get(), StandardCharsets.UTF_8)).getAsJsonObject();
                replace = old.has("replace") && old.get("replace").getAsBoolean();
                for (JsonElement e : old.getAsJsonArray("values")) {
                    if (e.isJsonPrimitive()) values.put(e.getAsString(), true);
                    else values.merge(e.getAsJsonObject().get("id").getAsString(), !e.getAsJsonObject().has("required") || e.getAsJsonObject().get("required").getAsBoolean(), (a, b) -> a && b);
                }
            } catch (RuntimeException e) {
                // a file that is not a tag: replaced
            }
        }
        for (String id : ids) values.merge(id, false, (a, b) -> a && b);
        out.put(file, serialize(values, replace));
    }

    static Supplier<byte[]> serialize(Map<String, Boolean> values, boolean replace) {
        JsonObject json = new JsonObject();
        json.addProperty("replace", replace);
        JsonArray array = new JsonArray();
        for (var e : values.entrySet()) {
            if (e.getValue()) {
                array.add(e.getKey());
            } else {
                JsonObject v = new JsonObject();
                v.addProperty("id", e.getKey());
                v.addProperty("required", false);
                array.add(v);
            }
        }
        json.add("values", array);
        byte[] bytes = json.toString().getBytes(StandardCharsets.UTF_8);
        return () -> bytes;
    }

    /** The ids a tag file lists (references as {@code #tag}); empty when there is no such file. For tests and diagnostics. */
    public static java.util.Set<String> read(Map<String, Supplier<byte[]>> out, String kind, String tag) {
        kind = normalizeKind(kind);
        int colon = tag.indexOf(':');
        Supplier<byte[]> s = out.get("data/" + tag.substring(0, colon) + "/tags/" + kind + "/" + tag.substring(colon + 1) + ".json");
        java.util.Set<String> ids = new java.util.LinkedHashSet<>();
        if (s == null) return ids;
        for (JsonElement e : JsonParser.parseString(new String(s.get(), StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonArray("values")) {
            ids.add(e.isJsonPrimitive() ? e.getAsString() : e.getAsJsonObject().get("id").getAsString());
        }
        return ids;
    }
}
