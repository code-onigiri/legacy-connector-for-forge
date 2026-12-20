package dev.modding.legacyconnector.compat.tinkers;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Stream;
import net.minecraftforge.fml.ModList;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Compat label (native Tinkers' Construct, mod id {@code modernfoundry} or {@code tconstruct}): the generated-pack writer the legacy Tinkers
 * exports share, with written/skipped counts per kind, and what the installed native mod's jar already ships.
 */
final class FoundryOut {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/FoundryTinkers");

    final Map<String, Supplier<byte[]>> out;
    /** Kind to {written, skipped}. */
    final Map<String, int[]> counts = new LinkedHashMap<>();
    /** Folder of the generated recipes ({@code foundry} for 1.7.10, {@code foundry1122} for 1.12.2): the two exports never share a file. */
    private final String folder;

    FoundryOut(Map<String, Supplier<byte[]>> out, String folder) {
        this.out = out;
        this.folder = folder;
    }

    void written(String kind) { counts.computeIfAbsent(kind, k -> new int[2])[0]++; }
    void skipped(String kind) { counts.computeIfAbsent(kind, k -> new int[2])[1]++; }
    /** Notes on why entries of a kind were skipped (a legacy fluid or item name), shown after the counts. */
    private final Map<String, Set<String>> notes = new LinkedHashMap<>();

    void skipped(String kind, String why) {
        skipped(kind);
        Set<String> set = notes.computeIfAbsent(kind, k -> new java.util.LinkedHashSet<>());
        if (why != null && set.size() < 8) set.add(why);
    }
    int next(String kind) { return counts.computeIfAbsent(kind, k -> new int[2])[0]; }

    void put(String path, JsonObject json, String kind) {
        byte[] bytes = json.toString().getBytes(StandardCharsets.UTF_8);
        out.put(path, () -> bytes);
        written(kind);
    }

    /** The id the next recipe of a kind gets ({@code legacyconnector:<folder>/<kind>_<n>}). */
    String recipeId(String kind) {
        return "legacyconnector:" + folder + "/" + kind + "_" + next(kind);
    }

    /** Writes a recipe document made for {@link #recipeId(String)} of the same kind. */
    void recipe(String kind, JsonObject json) {
        put("data/legacyconnector/recipes/" + folder + "/" + kind + "_" + next(kind) + ".json", json, kind);
    }

    String summary() {
        StringBuilder sb = new StringBuilder();
        counts.forEach((k, v) -> sb.append("\n  ").append(k).append(": ").append(v[0]).append(" written").append(v[1] > 0 ? ", " + v[1] + " skipped" : "")
                .append(notes.containsKey(k) ? " (no native counterpart for: " + String.join(", ", notes.get(k)) + ")" : ""));
        return sb.toString();
    }

    // ---- what the native jar ships -------------------------------------------------------------------------------------------------

    /**
     * Names (path below {@code folder}, without {@code .json}, {@code /} between nested folders) of the documents of a data folder of the
     * native mod's jar. The material and modifier folders are flat in both natives; nested names are kept whole so a nested document
     * is never taken for a top level one.
     */
    static Set<String> nativeNames(String folder) {
        Set<String> names = new HashSet<>();
        try {
            var file = ModList.get().getModFileById(FoundryData1710.NS);
            Path dir = file == null ? null : file.getFile().findResource("data/" + FoundryData1710.NS + "/" + folder);
            if (dir == null || !Files.isDirectory(dir)) return names;
            try (Stream<Path> files = Files.walk(dir)) {
                files.filter(p -> p.getFileName() != null && p.getFileName().toString().endsWith(".json")).forEach(p -> {
                    String rel = dir.relativize(p).toString().replace('\\', '/');
                    names.add(rel.substring(0, rel.length() - 5));
                });
            }
        } catch (IOException | RuntimeException e) {
            LOG.warn("Could not list native Tinkers data {}", folder, e);
        }
        return names;
    }

    /**
     * The native mod's modifiers a material may name: the data defined ones, and the ones defined in code that its own materials name
     * as traits ({@code overslime}, {@code dwarven}): those have no document but exist.
     */
    static Set<String> nativeModifiers() {
        Set<String> names = nativeNames("tinkering/modifiers");
        String prefix = FoundryData1710.NS + ":";
        try {
            var file = ModList.get().getModFileById(FoundryData1710.NS);
            Path dir = file == null ? null : file.getFile().findResource("data/" + FoundryData1710.NS + "/tinkering/materials/traits");
            if (dir == null || !Files.isDirectory(dir)) return names;
            try (Stream<Path> files = Files.walk(dir)) {
                for (Path p : files.filter(f -> f.toString().endsWith(".json")).toList()) {
                    try (Reader r = Files.newBufferedReader(p)) {
                        collectNames(JsonParser.parseReader(r), prefix, names);
                    } catch (IOException | RuntimeException ignored) {
                        // an unreadable document: its names are only missing from the list
                    }
                }
            }
        } catch (IOException | RuntimeException e) {
            LOG.warn("Could not list native Tinkers material traits", e);
        }
        return names;
    }

    private static void collectNames(JsonElement e, String prefix, Set<String> names) {
        if (e.isJsonArray()) {
            e.getAsJsonArray().forEach(c -> collectNames(c, prefix, names));
        } else if (e.isJsonObject()) {
            JsonObject o = e.getAsJsonObject();
            if (o.has("name") && o.get("name").isJsonPrimitive()) {
                String n = o.get("name").getAsString();
                if (n.startsWith(prefix)) names.add(n.substring(prefix.length()));
            }
            o.entrySet().forEach(c -> collectNames(c.getValue(), prefix, names));
        }
    }

    /** Whether the native mod ships an alloy making {@code fluidId} (its alloy documents are named after the output fluid). */
    static boolean nativeAlloy(String fluidId, Set<String> nativeAlloys) {
        return fluidId != null && nativeAlloys.contains(fluidId.substring(fluidId.indexOf(':') + 1));
    }
}
