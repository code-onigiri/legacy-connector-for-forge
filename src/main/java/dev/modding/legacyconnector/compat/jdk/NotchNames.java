package dev.modding.legacyconnector.compat.jdk;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Notch (obfuscated) member names at run time, for reflection on legacy game classes of the id-based versions (1.4.7, 1.5.2, 1.6.4).
 *
 * <p>Coremod-era libraries address the game by its notch names ({@code ObfMapping("asp", "b", "Ljava/util/Map;")}: ForgeMultipart reads
 * {@code TileEntity.classToNameMap} that way) and, because the game they run on is obfuscated, take the name as is. The shim declares MCP names, so
 * a lookup that fails is translated: owner class (by the shim class name) to its notch class, notch member to its SRG id, SRG id to the MCP name,
 * with the loader's own tables ({@code legacy/<version>/notch.txt}, {@code mappings/<version>/*.csv}). Only a failed lookup reaches here and each
 * step is a hash lookup.</p>
 */
public final class NotchNames {
    private static final String[] VERSIONS = {"1.6.4", "1.5.2", "1.4.7"};
    private static final Map<String, NotchNames> LOADED = new HashMap<>();

    /** mcp class (slash form, packaged or flat) to notch class */
    private final Map<String, String> classes = new HashMap<>();
    private final Map<String, String> fields = new HashMap<>();
    /** "notchOwner.notchName" to the srg names of every overload */
    private final Map<String, List<String>> methods = new HashMap<>();
    private final Map<String, String> srgFields = new HashMap<>();
    private final Map<String, String> srgMethods = new HashMap<>();
    /** "legacyOwner.mcpName" (this version's MCP names) to the SRG id, from {@code legacy/<version>/fields.txt} */
    private final Map<String, String> mcpFields = new HashMap<>();
    /** "legacyOwner.name" (MCP name or SRG id) to the 1.7.10 name: the F rows of the version's forward tables, merged as the loader merges them */
    private final Map<String, String> forwardFields = new HashMap<>();
    /** "legacyOwner.name" (MCP name or SRG id, any descriptor) to the 1.7.10 names of the version's forward M rows */
    private final Map<String, List<String>> forwardMethods = new HashMap<>();
    /** this version's MCP method name to its SRG ids (methods.csv read backwards; the csv has no owner) */
    private final Map<String, List<String>> mcpMethods = new HashMap<>();
    /** 1.7.10 class (slash form) to the legacy names the forward class renames map onto it */
    private final Map<String, List<String>> legacyClasses = new HashMap<>();

    private NotchNames() {}

    private static synchronized NotchNames of(String version) {
        return LOADED.computeIfAbsent(version, NotchNames::load);
    }

    /** The MCP name of the member the notch name {@code name} stands for on {@code owner} (a legacy game class or a subclass), or null. */
    public static String field(Class<?> owner, String name) {
        for (NotchNames t : tables()) {
            for (Class<?> c = owner; c != null && c != Object.class; c = c.getSuperclass()) {
                String srg = t.fields.get(t.notchOf(c) + "." + name);
                if (srg != null) {
                    String mcp = t.srgFields.get(srg);
                    if (mcp != null) return mcp;
                }
            }
        }
        return null;
    }

    /**
     * The 1.7.10 name of the field a legacy mod names {@code name} (its own version's MCP name, SRG id or notch name) on {@code owner} or a
     * superclass, through the same forward tables the loader renames the mod's bytecode with: a 1.6.4 mod asking
     * {@code NetServerHandler.ticksForFloatKick} by reflection gets 1.7.10's {@code NetHandlerPlayServer.floatingTickCount}. Null when no table
     * knows the name. Only a failed lookup reaches here.
     */
    public static String forwardField(Class<?> owner, String name) {
        for (NotchNames t : tables()) {
            for (Class<?> c = owner; c != null && c != Object.class; c = c.getSuperclass()) {
                String rel = rel(c);
                if (rel == null) continue;
                for (String legacy : t.legacyNamesOf(rel)) {
                    String hit = t.forwardFields.get(legacy + "." + name);
                    if (hit != null) return hit;
                    String srg = name.startsWith("field_") ? name : t.mcpFields.get(legacy + "." + name);
                    if (srg == null) srg = t.mcpFields.get("net/minecraft/src/" + legacy.substring(legacy.lastIndexOf('/') + 1) + "." + name);
                    if (srg == null) {
                        String notch = t.classes.get(legacy);
                        if (notch != null) srg = t.fields.get(notch + "." + name);
                    }
                    if (srg == null) continue;
                    hit = t.forwardFields.get(legacy + "." + srg);
                    if (hit == null) {
                        String mcp = t.srgFields.get(srg);
                        if (mcp != null) hit = t.forwardFields.get(legacy + "." + mcp);
                    }
                    if (hit != null) return hit;
                    // an SRG id 1.7.10 kept: its 1.7.10 MCP name
                    hit = SrgNames.field(c, srg);
                    if (hit != null && !hit.equals(name)) return hit;
                }
            }
        }
        return null;
    }

    /**
     * The 1.7.10 names a legacy mod's method name (its own version's MCP name, SRG id or notch name) may have on {@code owner} or a superclass,
     * through the forward M rows (any descriptor: the caller tries each with the parameter types it was given), then the 1.7.10 name of an SRG id
     * 1.7.10 kept. Empty when no table knows the name.
     */
    public static List<String> forwardMethods(Class<?> owner, String name) {
        List<String> out = new ArrayList<>(1);
        for (NotchNames t : tables()) {
            for (Class<?> c = owner; c != null && c != Object.class; c = c.getSuperclass()) {
                String rel = rel(c);
                if (rel == null) continue;
                for (String legacy : t.legacyNamesOf(rel)) {
                    addAll(out, t.forwardMethods.get(legacy + "." + name));
                    List<String> srgs = new ArrayList<>(2);
                    if (name.startsWith("func_")) srgs.add(name);
                    List<String> byMcp = t.mcpMethods.get(name);
                    if (byMcp != null) srgs.addAll(byMcp);
                    String notch = t.classes.get(legacy);
                    if (notch != null) {
                        List<String> byNotch = t.methods.get(notch + "." + name);
                        if (byNotch != null) srgs.addAll(byNotch);
                    }
                    for (String srg : srgs) {
                        addAll(out, t.forwardMethods.get(legacy + "." + srg));
                        String mcp = t.srgMethods.get(srg);
                        if (mcp != null) addAll(out, t.forwardMethods.get(legacy + "." + mcp));
                        String now = SrgNames.method(c, srg);
                        if (now != null && !now.equals(name) && !out.contains(now)) out.add(now);
                    }
                }
            }
        }
        return out;
    }

    private static void addAll(List<String> out, List<String> more) {
        if (more == null) return;
        for (String s : more) if (!out.contains(s)) out.add(s);
    }

    /** {@code rel} itself (a class no version renamed) and every legacy name the forward class renames map onto it. */
    private List<String> legacyNamesOf(String rel) {
        List<String> more = legacyClasses.get(rel);
        if (more == null) return List.of(rel);
        List<String> all = new ArrayList<>(more.size() + 1);
        all.add(rel);
        all.addAll(more);
        return all;
    }

    /** The slash-form 1.7.10 name of a shim or synthesized game class, or null. */
    private static String rel(Class<?> c) {
        String n = c.getName();
        for (String p : LegacyPrefixes.API_1710) {
            if (n.startsWith(p)) return n.substring(p.length()).replace('.', '/');
        }
        return null;
    }

    /** Whether the running mod set has mods of a version this class has tables for (1.6.4 and older). */
    static boolean active() {
        return tables().length > 0;
    }

    /** {@code name} and the MCP names it may stand for on {@code owner} in the older versions, when it is an SRG id or a notch name. */
    static List<String> legacyMethodNames(Class<?> owner, String name) {
        List<String> out = new ArrayList<>(2);
        out.add(name);
        if (name.startsWith("func_")) {
            for (NotchNames t : tables()) {
                String mcp = t.srgMethods.get(name);
                if (mcp != null && !out.contains(mcp)) out.add(mcp);
            }
        } else if (name.length() <= 3) {
            addAll(out, methods(owner, name));
        }
        return out;
    }

    /** The MCP names an overload of the notch method name {@code name} may have on {@code owner}, or an empty list. */
    public static List<String> methods(Class<?> owner, String name) {
        List<String> out = new ArrayList<>(1);
        for (NotchNames t : tables()) {
            for (Class<?> c = owner; c != null && c != Object.class; c = c.getSuperclass()) {
                List<String> srgs = t.methods.get(t.notchOf(c) + "." + name);
                if (srgs == null) continue;
                for (String srg : srgs) {
                    String mcp = t.srgMethods.get(srg);
                    if (mcp != null && !out.contains(mcp)) out.add(mcp);
                }
            }
        }
        return out;
    }

    private static volatile NotchNames[] active;

    private static NotchNames[] tables() {
        NotchNames[] a = active;
        if (a != null) return a;
        List<NotchNames> list = new ArrayList<>();
        java.util.Set<String> present = new java.util.HashSet<>();
        for (var m : dev.modding.legacyconnector.core.LegacyMods.all()) present.add(m.version);
        for (String v : VERSIONS) if (present.contains(v)) list.add(of(v));
        a = list.toArray(new NotchNames[0]);
        // the mod set is complete once mods run; before that an empty answer must not stick
        if (a.length > 0) active = a;
        return a;
    }

    /** The notch class name of a shim or synthesized game class, or a name no table has. */
    private String notchOf(Class<?> c) {
        String slash = rel(c);
        if (slash == null) return "?";
        String hit = classes.get(slash);
        if (hit == null) {
            // a class 1.7.10 renamed (NetServerHandler -> NetHandlerPlayServer): the notch name of its legacy name
            for (String legacy : legacyNamesOf(slash)) {
                hit = classes.get(legacy);
                if (hit != null) return hit;
            }
        }
        if (hit != null) return hit;
        // 1.4.7 lists the flat net/minecraft/src names
        int i = slash.lastIndexOf('/');
        hit = classes.get("net/minecraft/src/" + slash.substring(i + 1));
        return hit == null ? "?" : hit;
    }

    private static NotchNames load(String version) {
        NotchNames n = new NotchNames();
        String base = "legacyconnector/";
        read(base + "legacy/" + version + "/notch.txt", line -> {
            String[] p = line.split(" ");
            if (p.length < 4 && !(p.length == 3 && p[0].equals("C"))) return;
            switch (p[0]) {
                case "C" -> n.classes.put(p[2], p[1]);
                case "F" -> n.fields.put(p[1] + "." + p[2], p[3]);
                case "M" -> {
                    if (p.length >= 5) n.methods.computeIfAbsent(p[1] + "." + p[2], k -> new ArrayList<>(1)).add(p[4]);
                }
                default -> { }
            }
        });
        read(base + "mappings/" + version + "/fields.csv", line -> csv(line, n.srgFields));
        read(base + "mappings/" + version + "/methods.csv", line -> csv(line, n.srgMethods));
        for (var e : n.srgMethods.entrySet()) n.mcpMethods.computeIfAbsent(e.getValue(), k -> new ArrayList<>(1)).add(e.getKey());
        read(base + "legacy/" + version + "/fields.txt", line -> {
            // srg owner mcp desc static
            String[] p = line.split(" ");
            if (p.length >= 3) n.mcpFields.put(p[1] + "." + p[2], p[0]);
        });
        // the loader's forward tables, copied into the runtime under forward-names/ (build.gradle, processResources)
        for (String id : forwardIds(version)) {
            read(base + "forward-names/" + id + "/class-renames.tsv", line -> {
                if (line.isBlank() || line.startsWith("#")) return;
                String[] p = line.strip().split("\t");
                if (p.length >= 2) n.legacyClasses.computeIfAbsent(p[1], k -> new ArrayList<>(1)).add(p[0]);
            });
            // the loader's order: a later file (and a later version's table) wins
            for (String file : new String[] {"member-heuristic.tsv", "member-renames.tsv", "member-manual.tsv"}) {
                read(base + "forward-names/" + id + "/" + file, line -> {
                    String[] p = line.stripTrailing().split("\t");
                    if (p[0].equals("F") && p.length >= 4) n.forwardFields.put(p[1] + "." + p[2], p[3].strip());
                    if (p[0].equals("M") && p.length >= 5) {
                        List<String> names = n.forwardMethods.computeIfAbsent(p[1] + "." + p[2], k -> new ArrayList<>(1));
                        String now = p[4].strip();
                        names.remove(now);
                        names.add(0, now); // a later file wins: first
                    }
                });
            }
        }
        return n;
    }

    /** The forward tables a mod of {@code version} is translated with (LegacyVersion.forwardTableIds of the loader). */
    private static List<String> forwardIds(String version) {
        return switch (version) {
            case "1.4.7" -> List.of("1.6.4", "1.5.2", "1.4.7");
            case "1.5.2" -> List.of("1.6.4", "1.5.2");
            default -> List.of(version);
        };
    }

    private static void csv(String line, Map<String, String> out) {
        int a = line.indexOf(',');
        if (a <= 0) return;
        int b = line.indexOf(',', a + 1);
        out.put(line.substring(0, a), b < 0 ? line.substring(a + 1) : line.substring(a + 1, b));
    }

    private static void read(String resource, java.util.function.Consumer<String> sink) {
        // the tables ship with the loader (the FML service), which the game layer sees through its parent loaders
        for (ClassLoader loader : new ClassLoader[] {NotchNames.class.getClassLoader(), Thread.currentThread().getContextClassLoader(), ClassLoader.getSystemClassLoader()}) {
            if (loader == null) continue;
            try (InputStream in = loader.getResourceAsStream(resource)) {
                if (in == null) continue;
                BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                for (String line = reader.readLine(); line != null; line = reader.readLine()) sink.accept(line);
                return;
            } catch (IOException | RuntimeException e) {
                // try the next loader
            }
        }
    }
}
