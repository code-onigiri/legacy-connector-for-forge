package dev.modding.legacyconnector.core.report;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/** Text helpers of the in-game probe ({@link ProbeCommand}); no Minecraft types, so unit-testable. */
public final class ProbeText {
    private ProbeText() {}

    /** The class and its superclasses up to (not including) Object, e.g. {@code a.B <- c.D <- e.F}. */
    public static String classChain(Class<?> c) {
        if (c == null) return "(none)";
        StringBuilder sb = new StringBuilder();
        for (Class<?> k = c; k != null && k != Object.class; k = k.getSuperclass()) {
            if (sb.length() > 0) sb.append(" <- ");
            sb.append(k.getName());
        }
        return sb.toString();
    }

    /** The legacy Minecraft version a class belongs to by its package, or "" (a modern or mod class). */
    public static String legacyVersionOf(Class<?> c) {
        if (c == null) return "";
        String n = c.getName();
        for (Class<?> k = c; k != null; k = k.getSuperclass()) {
            n = k.getName();
            if (n.startsWith("legacyconnector.v1_7_10.")) return "1.7.10";
            if (n.startsWith("legacyconnector.v1_12_2.")) return "1.12.2";
            if (n.startsWith("legacyconnector.v1_6_4.")) return "1.6.4";
            if (n.startsWith("legacyconnector.vb1_7_3.")) return "Beta 1.7.3";
            if (n.startsWith("legacyconnector.v1_20_1.")) return "1.20.1";
        }
        return "";
    }

    /** At most {@code max} characters, with a marker saying how much was cut; one line. */
    public static String truncate(String s, int max) {
        if (s == null) return "null";
        String t = s.replace('\r', ' ').replace('\n', ' ');
        return t.length() <= max ? t : t.substring(0, max) + " ... [" + (t.length() - max) + " more characters]";
    }

    /**
     * The entries whose count grew between two snapshots ({@code key -> count}), largest growth first, as {@code key +N}.
     * An entry that is new in {@code now} counts from 0.
     */
    public static List<String> grown(Map<String, Long> before, Map<String, Long> now, int limit) {
        TreeMap<Long, List<String>> byGrowth = new TreeMap<>((a, b) -> Long.compare(b, a));
        for (var e : now.entrySet()) {
            long d = e.getValue() - before.getOrDefault(e.getKey(), 0L);
            if (d > 0) byGrowth.computeIfAbsent(d, k -> new ArrayList<>()).add(e.getKey());
        }
        List<String> out = new ArrayList<>();
        for (var e : byGrowth.entrySet()) {
            for (String k : e.getValue()) {
                if (out.size() >= limit) return out;
                out.add(k + " +" + e.getKey());
            }
        }
        return out;
    }

    /** A label as a file name: letters, digits, dot, dash and underscore kept, everything else an underscore, at most 120 characters. */
    public static String fileName(String label) {
        String f = label == null ? "" : label.replaceAll("[^A-Za-z0-9._-]", "_");
        if (f.isEmpty() || f.chars().allMatch(c -> c == '.')) f = "probe";
        return f.length() > 120 ? f.substring(0, 120) : f;
    }
}
