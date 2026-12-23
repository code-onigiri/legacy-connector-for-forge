package dev.modding.legacyconnector.loader.transform;

import java.io.BufferedReader;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Supplier;
import dev.modding.legacyconnector.loader.LegacyVersion;

/**
 * API a mod's newer version added, filled for that version's add-ons when the pack runs the mod's older version
 * ({@code legacyconnector/cross-fills.tsv} of the runtime jar). Rows, tab separated:
 * <pre>
 * api      version  anchor class  family:mod id     the rows below apply to add-ons of version when another version's jar holds the anchor
 * init     class                                    set up once at run time when the mod (as family:id of its older version) counts as loaded
 * class    old class  class                         a class the hosted version lacks, or one whose Minecraft superclass its add-ons need of their own;
 *                                                   the class standing for it is a fill class or the hosted version's own (moved or renamed)
 * members  api class  fill class  name,name,...     members the older version's class lacks (run time: core.crossversion.CrossFills)
 * </pre>
 * A row about a class the add-ons' own version holds does nothing: their own release of the mod is installed too, and they link to that.
 */
public final class CrossFillTable {
    public static final String RESOURCE = "legacyconnector/cross-fills.tsv";
    public static final CrossFillTable NONE = new CrossFillTable(Map.of(), Map.of(), Map.of());

    private final Map<String, String> classes;
    private final Map<String, Set<String>> members;
    /** {@code old class.field} to the item or block it held. */
    private final Map<String, StaticField> statics;

    /** An old static field's item ({@code block} false) or block, by its registered name ({@code mod id:name}). */
    public record StaticField(boolean block, String name) {}

    private CrossFillTable(Map<String, String> classes, Map<String, Set<String>> members, Map<String, StaticField> statics) {
        this.classes = classes;
        this.members = members;
        this.statics = statics;
    }

    /** The whole table, {@code include} rows replaced by the rows of the resources they name; {@code open} answers null for an absent one. */
    public static Supplier<InputStream> table(Function<String, InputStream> open) {
        return () -> {
            StringBuilder out = new StringBuilder();
            return append(RESOURCE, open, out) ? new ByteArrayInputStream(out.toString().getBytes(StandardCharsets.UTF_8)) : null;
        };
    }

    private static boolean append(String resource, Function<String, InputStream> open, StringBuilder out) {
        try (InputStream in = open.apply(resource)) {
            if (in == null) return false;
            for (String l : new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList()) {
                if (!l.startsWith("include\t")) out.append(l).append('\n');
                else if (!append(l.substring("include\t".length()).strip(), open, out)) throw new IOException(resource + " includes a resource that is absent: " + l);
            }
            return true;
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** The rows for add-ons of {@code family} in a pack whose classes {@code owners} places (class to the one family that holds it). */
    public static CrossFillTable forFamily(LegacyVersion family, Map<String, LegacyVersion> owners, InputStream table) throws IOException {
        if (table == null) return NONE;
        Map<String, String> classes = new HashMap<>();
        Map<String, Set<String>> members = new HashMap<>();
        Map<String, StaticField> statics = new HashMap<>();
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
                    if (active && owners.get(c[1]) != family) classes.put(c[1], c[2]);
                }
                case "members" -> {
                    if (active && owners.get(c[1]) != family) for (String m : c[3].split(",")) members.computeIfAbsent(c[1], k -> new HashSet<>()).add(m.strip());
                }
                case "static" -> {
                    if (!c[2].equals("item") && !c[2].equals("block")) throw new IOException("neither item nor block in " + RESOURCE + ": " + l);
                    if (active && owners.get(c[1]) != family) for (String f : c[4].split(",")) {
                        String[] named = f.strip().split("=");
                        statics.put(c[1] + "." + named[0], new StaticField(c[2].equals("block"), c[3] + ":" + named[named.length - 1]));
                    }
                }
                case "init" -> { } // the run time's (core.crossversion.CrossFills)
                default -> throw new IOException("unknown row in " + RESOURCE + ": " + l);
            }
        }
        return classes.isEmpty() && members.isEmpty() && statics.isEmpty() ? NONE : new CrossFillTable(classes, members, statics);
    }

    /** The class standing for {@code internalName}, or null. */
    public String classFor(String internalName) {
        return classes.get(internalName);
    }

    public boolean fillsMember(String owner, String name) {
        return members.getOrDefault(owner, Set.of()).contains(name);
    }

    /** The item or block an old class's static field held, or null. */
    public StaticField staticField(String owner, String name) {
        return statics.isEmpty() ? null : statics.get(owner + "." + name);
    }

    public boolean isEmpty() {
        return classes.isEmpty() && members.isEmpty() && statics.isEmpty();
    }

    /** For cache keys: what the table changes in a translation. */
    public String fingerprint() {
        Map<String, String> sorted = new java.util.TreeMap<>();
        members.forEach((owner, names) -> sorted.put(owner, new java.util.TreeSet<>(names).toString()));
        return new java.util.TreeMap<>(classes) + "|" + sorted + (statics.isEmpty() ? "" : "|" + new java.util.TreeMap<>(statics));
    }
}
