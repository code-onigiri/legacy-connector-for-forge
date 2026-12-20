package dev.modding.legacyconnector.loader.transform;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import dev.modding.legacyconnector.loader.LegacyVersion;

/**
 * API a mod's newer version added, filled for that version's add-ons when the pack runs the mod's older version
 * ({@code legacyconnector/cross-fills.tsv} of the runtime jar). Rows, tab separated:
 * <pre>
 * api      version  anchor class  family:mod id     the rows below apply to add-ons of version when another version's jar holds the anchor
 * init     class                                    set up once at run time when the mod (as family:id of its older version) counts as loaded
 * class    old class  fill class                    a class the older version lacks, or one whose Minecraft superclass its add-ons need of their own
 * members  api class  fill class  name,name,...     members the older version's class lacks (run time: core.crossversion.CrossFills)
 * </pre>
 */
public final class CrossFillTable {
    public static final String RESOURCE = "legacyconnector/cross-fills.tsv";
    public static final CrossFillTable NONE = new CrossFillTable(Map.of(), Map.of());

    private final Map<String, String> classes;
    private final Map<String, Set<String>> members;

    private CrossFillTable(Map<String, String> classes, Map<String, Set<String>> members) {
        this.classes = classes;
        this.members = members;
    }

    /** The rows for add-ons of {@code family} in a pack whose classes {@code owners} places (class to the one family that holds it). */
    public static CrossFillTable forFamily(LegacyVersion family, Map<String, LegacyVersion> owners, InputStream table) throws IOException {
        if (table == null) return NONE;
        Map<String, String> classes = new HashMap<>();
        Map<String, Set<String>> members = new HashMap<>();
        boolean active = false;
        BufferedReader r = new BufferedReader(new InputStreamReader(table, StandardCharsets.UTF_8));
        for (String l; (l = r.readLine()) != null; ) {
            if (l.isBlank() || l.startsWith("#")) continue;
            String[] c = l.split("\t");
            switch (c[0]) {
                case "api" -> {
                    LegacyVersion holder = owners.get(c[2]);
                    active = family.id().equals(c[1]) && holder != null && holder != family;
                }
                case "class" -> {
                    if (active) classes.put(c[1], c[2]);
                }
                case "members" -> {
                    if (active) for (String m : c[3].split(",")) members.computeIfAbsent(c[1], k -> new HashSet<>()).add(m.strip());
                }
                case "init" -> { } // the run time's (core.crossversion.CrossFills)
                default -> throw new IOException("unknown row in " + RESOURCE + ": " + l);
            }
        }
        return classes.isEmpty() && members.isEmpty() ? NONE : new CrossFillTable(classes, members);
    }

    /** The class standing for {@code internalName}, or null. */
    public String classFor(String internalName) {
        return classes.get(internalName);
    }

    public boolean fillsMember(String owner, String name) {
        return members.getOrDefault(owner, Set.of()).contains(name);
    }

    public boolean isEmpty() {
        return classes.isEmpty() && members.isEmpty();
    }

    /** For cache keys: what the table changes in a translation. */
    public String fingerprint() {
        Map<String, String> sorted = new java.util.TreeMap<>();
        members.forEach((owner, names) -> sorted.put(owner, new java.util.TreeSet<>(names).toString()));
        return new java.util.TreeMap<>(classes) + "|" + sorted;
    }
}
