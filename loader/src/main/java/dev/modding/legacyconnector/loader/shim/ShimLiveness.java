package dev.modding.legacyconnector.loader.shim;

import java.io.BufferedReader;
import java.io.BufferedWriter;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.TreeMap;

/**
 * What the layer does with the shim, generated at build time next to the shim index ({@link ShimLivenessGenerator},
 * {@code legacyconnector/shim-liveness.txt}). Method keys are declaration keys {@code owner.name+desc}, field keys
 * {@code owner.name:desc} ({@code owner} the declaring shim class, internal name).
 *
 * <ul>
 * <li>{@code methodTier}: {@code L} a call from the layer reaches it (so a legacy mod's override of it can run); {@code S} only the body of a
 * method nothing live calls refers to it; absent: nothing calls it (dead).</li>
 * <li>{@code stubs}: the method body is a stub that no shim subclass implements: {@code E} empty, {@code C:v} returns a constant, {@code T}
 * throws, {@code G:f} / {@code SS:f} a virtual-field accessor that only reads / writes the shim's own field {@code f}.</li>
 * <li>{@code fieldWrite}: {@code W} the layer (or a live shim method) writes the field after construction, {@code I} only constructors and static
 * initialisers write it, {@code S} only code nothing live runs; absent: never written. {@code fieldRead}: {@code R} read by live code, {@code S}
 * by dead shim code only; absent: never read.</li>
 * </ul>
 * Calls through {@code mcc$get$} / {@code mcc$set$} are method calls of those static accessors and are classified like any other method.
 */
public final class ShimLiveness {
    public static final String RESOURCE = "legacyconnector/shim-liveness.txt";

    public final Map<String, Character> methodTier = new HashMap<>();
    public final Map<String, String> stubs = new HashMap<>();
    public final Map<String, Character> fieldWrite = new HashMap<>();
    public final Map<String, Character> fieldRead = new HashMap<>();
    /** Shim classes constructed by some other class (the layer posts them); a facade event not in here is never posted. */
    public final java.util.Set<String> built = new java.util.TreeSet<>();
    public int classes;
    public int methods;

    public static ShimLiveness empty() {
        return new ShimLiveness();
    }

    public boolean isEmpty() {
        return methodTier.isEmpty();
    }

    /** {@code L}, {@code S} or {@code 0} (dead). */
    public char tier(String methodKey) {
        Character c = methodTier.get(methodKey);
        return c == null ? '0' : c;
    }

    public String stub(String methodKey) {
        return stubs.get(methodKey);
    }

    /** {@code W}, {@code I}, {@code S} or {@code 0} (never written). */
    public char written(String fieldKey) {
        Character c = fieldWrite.get(fieldKey);
        return c == null ? '0' : c;
    }

    /** {@code R}, {@code S} or {@code 0} (never read). */
    public char read(String fieldKey) {
        Character c = fieldRead.get(fieldKey);
        return c == null ? '0' : c;
    }

    public void write(Writer out) throws IOException {
        BufferedWriter w = new BufferedWriter(out);
        w.write("# shim liveness: classes=" + classes + " methods=" + methods + " live=" + methodTier.values().stream().filter(c -> c == 'L').count()
                + " shimOnly=" + methodTier.values().stream().filter(c -> c == 'S').count() + " stubs=" + stubs.size() + "\n");
        for (var e : new TreeMap<>(methodTier).entrySet()) w.write("M " + e.getValue() + " " + e.getKey() + "\n");
        for (var e : new TreeMap<>(stubs).entrySet()) w.write("K " + e.getValue() + " " + e.getKey() + "\n");
        for (var e : new TreeMap<>(fieldWrite).entrySet()) w.write("FW " + e.getValue() + " " + e.getKey() + "\n");
        for (var e : new TreeMap<>(fieldRead).entrySet()) w.write("FR " + e.getValue() + " " + e.getKey() + "\n");
        for (String b : built) w.write("B - " + b + "\n");
        w.flush();
    }

    public static ShimLiveness read(InputStream in) throws IOException {
        ShimLiveness l = new ShimLiveness();
        try (BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
            String line;
            while ((line = r.readLine()) != null) {
                if (line.isEmpty() || line.charAt(0) == '#') continue;
                String[] p = line.split(" ", 3);
                switch (p[0]) {
                    case "M" -> l.methodTier.put(p[2], p[1].charAt(0));
                    case "K" -> l.stubs.put(p[2], p[1]);
                    case "FW" -> l.fieldWrite.put(p[2], p[1].charAt(0));
                    case "B" -> l.built.add(p[2]);
                    case "FR" -> l.fieldRead.put(p[2], p[1].charAt(0));
                    default -> throw new IOException("Bad shim liveness line: " + line);
                }
            }
        }
        return l;
    }
}
