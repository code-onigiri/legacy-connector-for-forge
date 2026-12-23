package dev.modding.legacyconnector.core;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.TreeMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The names legacy subtypes were registered under, kept across starts so an id never changes back to a number (or to another name) on a
 * start where the mod cannot name the subtype. Also holds names of subtypes that their mod could only give once it had fully loaded. A subtype is registered while its mod is still loading,
 * and some mods build a subtype's name from state that is filled later (their own item tables, the entity list, a language file their
 * own loader reads): it then has no name yet and is registered as {@code <base>_<number>}. Once every mod has loaded (and again when the
 * game's languages are loaded) the layer asks the numbered subtypes for their names, keeps them in
 * {@code config/legacyconnector/learned-names.txt} and registers each one under its name from the next start on. The numbered id stays an
 * alias, so worlds saved meanwhile keep their items. The file is kept (never rewritten without its entries), since a world saved with a
 * learned name needs it to resolve that name.
 */
public final class LearnedNames {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Names");
    /** namespace TAB derived numbered path -> learned path. */
    private static Map<String, String> names;
    /** namespace TAB derived numbered path -> the names the subtype had before (an earlier build named it differently). */
    private static final Map<String, java.util.List<String>> FORMERS = new java.util.HashMap<>();
    /** namespace TAB learned path -> the subtypes (keys of {@link #names}) it is the name of; built on first use, null after a change made outside {@link #put}. */
    private static Map<String, java.util.Set<String>> owners;
    private static boolean changed;
    /** Unit tests: names set by hand, never written. */
    private static boolean testing;

    /** The file's first line since a kept name always is the id in use ({@link #correct}). */
    private static final String CURRENT = "# format 2";

    private LearnedNames() {
    }

    private static Path file() {
        return net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get().resolve("legacyconnector").resolve("learned-names.txt");
    }

    /** Off outside a game (unit tests): no config folder, so nothing is kept between calls either. */
    private static boolean off;

    private static synchronized Map<String, String> names() {
        if (names != null) return names;
        names = new TreeMap<>();
        Path f;
        try {
            f = file();
            if (f == null) throw new IllegalStateException("no config folder");
        } catch (RuntimeException | LinkageError e) {
            off = true;
            return names;
        }
        try {
            if (Files.isRegularFile(f)) {
                var lines = Files.readAllLines(f, StandardCharsets.UTF_8);
                for (String line : lines) {
                    if (line.isBlank() || line.startsWith("#")) continue;
                    String[] c = line.split("\t");
                    if (c.length >= 3 && NameMappings.ownPath(c[2]) != null) names.put(c[0] + "\t" + c[1], c[2]);
                    if (c.length >= 4 && !c[3].isBlank()) {
                        for (String former : c[3].split(",")) if (NameMappings.ownPath(former) != null) FORMERS.computeIfAbsent(c[0] + "\t" + c[1], k -> new java.util.ArrayList<>()).add(former);
                    }
                }
                if (!lines.contains(CURRENT)) {
                    Path last = f.resolveSibling("names.txt");
                    int corrected = Files.isRegularFile(last) ? correct(Files.readAllLines(last, StandardCharsets.UTF_8)) : 0;
                    if (corrected > 0) LOG.info("{} kept subtype name(s) were not the ids of the last start; corrected to those", corrected);
                    changed = true;
                }
            }
        } catch (IOException | RuntimeException e) {
            LOG.warn("Could not read the learned subtype names", e);
        }
        return names;
    }

    /**
     * Earlier builds could keep one name for several subtypes and register all but one of them under another id. The ids of the last start
     * (the rows of names.txt) are what its worlds were saved with, so each kept name that differs becomes the id the subtype had.
     */
    private static int correct(java.util.List<String> lastStart) {
        int corrected = 0;
        boolean items = false;
        for (String line : lastStart) {
            if (line.startsWith("[")) items = line.startsWith("[" + NameMappings.Kind.BLOCK_ITEM.file + "]");
            String[] c = line.strip().split("\\s+");
            if (!items || c.length != 4 || !c[3].equals("name") && !c[3].equals("cached") || !c[2].startsWith(c[0] + ":")) continue;
            String key = c[0] + "\t" + c[1], id = c[2].substring(c[0].length() + 1), kept = names.get(key);
            if (kept == null || kept.equals(id) || NameMappings.ownPath(id) == null) continue;
            // still under its number: the name was learned during that start, for this one
            if (id.endsWith(c[1].substring(c[1].lastIndexOf('_') + 1)) && !id.startsWith(kept)) continue;
            names.put(key, id);
            var formers = FORMERS.computeIfAbsent(key, k -> new java.util.ArrayList<>());
            formers.remove(id);
            if (!formers.contains(kept)) formers.add(kept);
            corrected++;
        }
        return corrected;
    }

    /** The learned name of a numbered subtype (its derived id), or null. */
    public static String get(String namespace, String derivedPath) {
        Map<String, String> n = names();
        return off ? null : n.get(namespace + "\t" + derivedPath);
    }

    /** Whether a learned name is in use by any entry (two subtypes never learn the same name). */
    public static synchronized boolean used(String namespace, String path) {
        return !owners(namespace, path).isEmpty();
    }

    /** Whether a learned name is that of a subtype other than {@code derivedPath}. */
    public static synchronized boolean usedByOther(String namespace, String path, String derivedPath) {
        for (String key : owners(namespace, path)) if (!key.equals(namespace + "\t" + derivedPath)) return true;
        return false;
    }

    private static java.util.Set<String> owners(String namespace, String path) {
        Map<String, String> known = names();
        if (owners == null) {
            owners = new java.util.HashMap<>();
            known.forEach((key, name) -> owners.computeIfAbsent(key.substring(0, key.indexOf('\t') + 1) + name, k -> new java.util.HashSet<>()).add(key));
        }
        return owners.getOrDefault(namespace + "\t" + path, java.util.Set.of());
    }

    /** Sets a subtype's name; returns the one it had, or null. */
    private static String put(String namespace, String key, String name) {
        String old = names().put(key, name);
        if (owners != null) {
            if (old != null) owners.getOrDefault(namespace + "\t" + old, new java.util.HashSet<>()).remove(key);
            owners.computeIfAbsent(namespace + "\t" + name, k -> new java.util.HashSet<>()).add(key);
        }
        return old;
    }

    /** Records the name a numbered subtype shows now; true when it is new. */
    public static synchronized boolean learn(String namespace, String derivedPath, String name) {
        String key = namespace + "\t" + derivedPath;
        if (names().containsKey(key) || off) return false;
        put(namespace, key, name);
        changed = true;
        return true;
    }

    /**
     * The subtype is named differently now (other content holds the name it had): it is registered under the new name,
     * and the one it had stays a former name, so ids saved under it keep resolving (aliased by the caller).
     */
    public static synchronized void rename(String namespace, String derivedPath, String name) {
        if (off) return;
        String key = namespace + "\t" + derivedPath;
        String old = put(namespace, key, name);
        if (old != null && !old.equals(name)) {
            var f = FORMERS.computeIfAbsent(key, k -> new java.util.ArrayList<>());
            if (!f.contains(old)) f.add(old);
        }
        changed = true;
    }

    /** The names a subtype had before it was renamed (oldest first); empty when it never was. */
    public static synchronized java.util.List<String> formers(String namespace, String derivedPath) {
        names();
        return off ? java.util.List.of() : java.util.List.copyOf(FORMERS.getOrDefault(namespace + "\t" + derivedPath, java.util.List.of()));
    }

    /** Unit tests: these names (namespace TAB derived path -> name) and no former ones, nothing read or written. */
    static synchronized void useForTests(Map<String, String> learned) {
        names = new TreeMap<>(learned);
        owners = null;
        FORMERS.clear();
        off = false;
        testing = true;
        changed = false;
    }

    /** Unit tests: {@link #correct} on the names set by {@link #useForTests}. */
    static synchronized int correctForTests(java.util.List<String> lastStart) {
        owners = null;
        return correct(lastStart);
    }

    /** Unit tests: back to reading the (absent) config folder, which turns learned names off. */
    static synchronized void resetForTests() {
        names = null;
        owners = null;
        FORMERS.clear();
        off = false;
        testing = false;
        changed = false;
    }

    /** Writes the file when anything was learned. */
    public static synchronized void save() {
        if (!changed || off || testing) return;
        changed = false;
        StringBuilder sb = new StringBuilder();
        sb.append(CURRENT).append('\n');
        sb.append("# Legacy Connector: the names of legacy subtypes, kept so their ids stay the same across starts (docs/wiki/Bridges.md, \"Subtype ids\").\n")
                .append("# namespace<TAB>numbered id<TAB>name. Used from the next start on; the numbered id stays an alias. Keep this file: a world saved\n")
                .append("# with a learned name needs it. Delete a line to give that subtype its number back. A fourth column lists names the subtype\n")
                .append("# had before it was renamed: they stay aliases of its name.\n");
        names().forEach((k, v) -> {
            sb.append(k).append('\t').append(v);
            var f = FORMERS.get(k);
            if (f != null && !f.isEmpty()) sb.append('\t').append(String.join(",", f));
            sb.append('\n');
        });
        try {
            Files.createDirectories(file().getParent());
            Files.writeString(file(), sb.toString(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOG.warn("Could not write {}", file(), e);
        }
    }
}
