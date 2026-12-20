package dev.modding.legacyconnector.loader.mapping;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The SRG ids of an older game whose member is not the same member in 1.20.1, though 1.20.1 has the id too.
 *
 * <p>{@link SrgMojangTable#loadChain} gives an older jar the 1.20.1 name of every id 1.20.1 still has, on the premise that an SRG id stays with its
 * member. MCPConfig does not keep to it: between 1.19.2 and 1.20.1 about a thousand ids changed name, and apart from about forty real renames they
 * were handed to other members ({@code ArmorMaterial.getDurabilityForSlot} became {@code getDefenseForType}, {@code renderHeader} and
 * {@code renderDecorations} swapped, {@code OverworldBiomes.jungle()} became {@code darkForest(...)}, javac's lambda numbers shifted). Such an id
 * must keep the older name: the stage rows are written against the older names, and the newer one names another method.
 *
 * <p>An id counts as the same member when it names, in both versions, a member of the same Mojang owner with the same Mojang descriptor (a rename);
 * lambdas never count as the same (their numbers are javac's order). Built at build time from both versions' MCPConfig {@code joined.tsrg} and
 * Mojang {@code client.txt}; the output is a list of SRG ids only, like the table it corrects, and is not committed.
 */
public final class SrgIdentityChanges {
    private SrgIdentityChanges() {}

    private static final Pattern CLASS = Pattern.compile("^(\\S+) -> (\\S+):$");
    private static final Pattern METHOD = Pattern.compile("^(?:\\d+:\\d+:)?(\\S+) (\\S+)\\((.*?)\\)(?::\\d+:\\d+)? -> (\\S+)$");
    private static final Pattern FIELD = Pattern.compile("^(\\S+) (\\S+) -> (\\S+)$");
    private static final Pattern OBJECT = Pattern.compile("L([^;]+);");
    private static final Map<String, String> PRIMITIVES = Map.of("int", "I", "long", "J", "float", "F", "double", "D", "boolean", "Z", "byte", "B",
            "char", "C", "short", "S", "void", "V");

    /** A member as Mojang names it: owner, name, descriptor (a field's descriptor is its type). */
    record Member(String owner, String name, String desc) {
        String ownerAndDesc() {
            return owner + " " + desc;
        }
    }

    /**
     * {@code <old joined.tsrg> <old client.txt> <1.20.1 joined.tsrg> <1.20.1 client.txt> <out> [<between joined.tsrg> <between client.txt>]...}: the
     * optional pairs are versions between the old one and 1.20.1 (1.19.2 for 1.18.2), whose tables {@link SrgMojangTable#loadChain} also lays over the
     * old one; an id any of them handed to another member is listed.
     */
    public static void main(String[] args) throws IOException {
        if (args.length < 5 || args.length % 2 == 0) {
            throw new IllegalArgumentException("Usage: SrgIdentityChanges <old joined.tsrg> <old client.txt> <new joined.tsrg> <new client.txt> <out> [<between joined.tsrg> <between client.txt>]...");
        }
        Set<String> changed = new TreeSet<>(changed(Path.of(args[0]), Path.of(args[1]), Path.of(args[2]), Path.of(args[3])));
        for (int i = 5; i + 1 < args.length; i += 2) changed.addAll(changed(Path.of(args[0]), Path.of(args[1]), Path.of(args[i]), Path.of(args[i + 1])));
        Path out = Path.of(args[4]);
        Files.createDirectories(out.toAbsolutePath().getParent());
        try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(out, StandardCharsets.UTF_8))) {
            for (String id : changed) w.println(id);
            if (w.checkError()) throw new IOException("Could not write " + out);
        }
        System.out.println("SRG ids whose member changed: " + changed.size());
    }

    /** The ids both versions have whose member differs (see the class comment); empty for a joined file that is not tsrg2 (no shared ids). */
    public static Set<String> changed(Path oldTsrg, Path oldClient, Path newTsrg, Path newClient) throws IOException {
        Map<String, Set<Member>> older = resolve(oldTsrg, oldClient);
        Map<String, Set<Member>> newer = resolve(newTsrg, newClient);
        Set<String> out = new TreeSet<>();
        for (var e : older.entrySet()) {
            Set<Member> now = newer.get(e.getKey());
            if (now == null) continue;
            Set<String> oldNames = names(e.getValue());
            Set<String> newNames = names(now);
            if (oldNames.equals(newNames)) continue;
            boolean lambda = oldNames.stream().anyMatch(n -> n.startsWith("lambda$")) || newNames.stream().anyMatch(n -> n.startsWith("lambda$"));
            boolean same = false;
            if (!lambda) {
                Set<String> was = new HashSet<>();
                for (Member m : e.getValue()) was.add(m.ownerAndDesc());
                for (Member m : now) if (was.contains(m.ownerAndDesc())) same = true;
            }
            if (!same) out.add(e.getKey());
        }
        return out;
    }

    private static Set<String> names(Set<Member> members) {
        Set<String> out = new HashSet<>();
        for (Member m : members) out.add(m.name());
        return out;
    }

    /** SRG id -> the Mojang members it stands for (an override shares its parent's id). */
    static Map<String, Set<Member>> resolve(Path tsrg, Path client) throws IOException {
        Map<String, String> ids = tsrg2(tsrg);
        Map<String, Set<Member>> out = new HashMap<>();
        if (ids.isEmpty()) return out;
        Map<String, String> mojangToObf = new HashMap<>();
        // first pass: the class names (descriptors of the second pass need all of them)
        try (BufferedReader r = Files.newBufferedReader(client, StandardCharsets.UTF_8)) {
            for (String line; (line = r.readLine()) != null;) {
                if (line.startsWith("#") || line.startsWith(" ")) continue;
                Matcher m = CLASS.matcher(line.trim());
                if (m.matches()) mojangToObf.put(m.group(1).replace('.', '/'), m.group(2).replace('.', '/'));
            }
        }
        try (BufferedReader r = Files.newBufferedReader(client, StandardCharsets.UTF_8)) {
            String owner = null;
            for (String line; (line = r.readLine()) != null;) {
                if (line.startsWith("#")) continue;
                if (!line.startsWith(" ")) {
                    Matcher m = CLASS.matcher(line.trim());
                    owner = m.matches() ? m.group(1).replace('.', '/') : null;
                    continue;
                }
                if (owner == null) continue;
                String obfOwner = mojangToObf.get(owner);
                String s = line.trim();
                Matcher m = METHOD.matcher(s);
                if (m.matches()) {
                    StringBuilder desc = new StringBuilder("(");
                    for (String a : m.group(3).split(",")) if (!a.isEmpty()) desc.append(type(a));
                    desc.append(')').append(type(m.group(1)));
                    String id = ids.get(obfOwner + " " + m.group(4) + " " + obfDesc(desc.toString(), mojangToObf));
                    if (id != null) out.computeIfAbsent(id, k -> new HashSet<>()).add(new Member(owner, m.group(2), desc.toString()));
                    continue;
                }
                m = FIELD.matcher(s);
                if (m.matches()) {
                    String id = ids.get(obfOwner + " " + m.group(3));
                    if (id != null) out.computeIfAbsent(id, k -> new HashSet<>()).add(new Member(owner, m.group(2), type(m.group(1))));
                }
            }
        }
        return out;
    }

    /** "obfOwner obfName obfDesc" (methods) or "obfOwner obfName" (fields) -> SRG id; empty for a file that is not tsrg2. */
    static Map<String, String> tsrg2(Path tsrg) throws IOException {
        Map<String, String> out = new HashMap<>();
        try (BufferedReader r = Files.newBufferedReader(tsrg, StandardCharsets.UTF_8)) {
            String header = r.readLine();
            if (header == null || !header.startsWith("tsrg2 ")) return out;
            String cls = null;
            for (String line; (line = r.readLine()) != null;) {
                if (line.isEmpty()) continue;
                if (!line.startsWith("\t")) {
                    cls = line.split(" ")[0];
                    continue;
                }
                if (line.startsWith("\t\t") || cls == null) continue;
                String[] p = line.trim().split(" ");
                if (p.length == 4) out.put(cls + " " + p[0] + " " + p[1], p[2]);
                else if (p.length == 3) out.put(cls + " " + p[0], p[1]);
            }
        }
        return out;
    }

    private static String type(String t) {
        int dims = 0;
        while (t.endsWith("[]")) {
            dims++;
            t = t.substring(0, t.length() - 2);
        }
        String base = PRIMITIVES.get(t);
        if (base == null) base = "L" + t.replace('.', '/') + ";";
        return "[".repeat(dims) + base;
    }

    private static String obfDesc(String desc, Map<String, String> mojangToObf) {
        Matcher m = OBJECT.matcher(desc);
        StringBuilder sb = new StringBuilder();
        while (m.find()) m.appendReplacement(sb, Matcher.quoteReplacement("L" + mojangToObf.getOrDefault(m.group(1), m.group(1)) + ";"));
        m.appendTail(sb);
        return sb.toString();
    }
}
