package dev.modding.legacyconnector.core.crossversion;

import java.io.InputStream;
import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Members a mod's newer version added to its API, for add-ons of that version running on the older one: static methods of a fill class stand for
 * them (an instance member's receiver comes first, a constructor is {@code create}, a field its getter's name). The table
 * {@code legacyconnector/cross-fills.tsv} names the fill class of each API class; the loader reads the same table ({@code CrossFillTable}), so
 * an add-on whose only missing members are filled counts as fitting. A fill also wins over a member the older version has.
 */
public final class CrossFills {
    private static final Logger LOG = LoggerFactory.getLogger("Legacy Connector");
    static final String TABLE = "/legacyconnector/cross-fills.tsv";

    /** API class (internal name) to the fill class's name and the members it fills. */
    private static final Map<String, Map<String, String>> FILLS = read();

    private CrossFills() {}

    /** The table's lines, {@code include} rows replaced by the lines of the resources they name (as the loader reads it); none when it is absent. */
    static List<String> lines(String resource) throws java.io.IOException {
        List<String> out = new ArrayList<>();
        try (InputStream in = CrossFills.class.getResourceAsStream(resource)) {
            if (in == null) return out;
            for (String l : new String(in.readAllBytes(), StandardCharsets.UTF_8).lines().toList()) {
                if (l.startsWith("include\t")) out.addAll(lines("/" + l.substring("include\t".length()).strip()));
                else out.add(l);
            }
        }
        return out;
    }

    private static Map<String, Map<String, String>> read() {
        Map<String, Map<String, String>> out = new HashMap<>();
        try {
            for (String l : lines(TABLE)) {
                String[] c = l.split("\t");
                if (c.length < 4 || !c[0].equals("members")) continue;
                var members = out.computeIfAbsent(c[1], k -> new HashMap<>());
                for (String m : c[3].split(",")) members.put(m.strip(), c[2].replace('/', '.'));
            }
        } catch (java.io.IOException e) {
            LOG.warn("Legacy Connector: {} cannot be read: {}", TABLE, e.toString());
        }
        return out;
    }

    /**
     * Runs the {@code init} classes' {@code install()} of the APIs an older version's jar serves in this game (the anchor class is there, and the
     * loader counted the mod as fitting). Called once, before the newer family's mods are set up.
     */
    public static void install(String family) {
        try {
            boolean active = false;
            for (String l : lines(TABLE)) {
                String[] c = l.split("\t");
                if (c[0].equals("api")) {
                    active = c[1].equals(family) && c.length > 3 && dev.modding.legacyconnector.core.flags.Flags.CROSS_VERSION_MODS.get("").contains(c[3]);
                } else if (active && c[0].equals("init")) {
                    try {
                        Class.forName(c[1].replace('/', '.'), true, CrossFills.class.getClassLoader()).getMethod("install").invoke(null);
                    } catch (ReflectiveOperationException | LinkageError e) {
                        LOG.error("Legacy Connector: {} could not be set up", c[1], e);
                    }
                }
            }
        } catch (java.io.IOException e) {
            LOG.warn("Legacy Connector: {} cannot be read: {}", TABLE, e.toString());
        }
    }

    /** The fill of a member as a handle of exactly {@code type}'s shape, or null when the member is not filled (or not with these parameters). */
    static MethodHandle find(MethodHandles.Lookup caller, String owner, String member, MethodType type, int kind) throws ReflectiveOperationException {
        var members = FILLS.get(owner);
        String fill = members == null ? null : members.get(member);
        if (fill == null) return null;
        String name = member.equals("<init>") ? "create" : member;
        if (kind == CrossCalls.PUT_FIELD || kind == CrossCalls.PUT_STATIC) return null;
        Class<?> c = Class.forName(fill, true, CrossFills.class.getClassLoader());
        List<Method> fits = new ArrayList<>();
        for (Method m : c.getDeclaredMethods()) {
            if (!m.getName().equals(name) || !Modifier.isStatic(m.getModifiers()) || !Modifier.isPublic(m.getModifiers()) || m.getParameterCount() != type.parameterCount()) continue;
            boolean ok = true;
            for (int i = 0; ok && i < type.parameterCount(); i++) {
                Class<?> a = type.parameterType(i), b = m.getParameterTypes()[i];
                ok = a == b || !a.isPrimitive() && !b.isPrimitive() && b.isAssignableFrom(a);
            }
            if (ok) fits.add(m);
        }
        if (fits.size() != 1) return null;
        MethodHandle h = MethodHandles.publicLookup().unreflect(fits.get(0)).asFixedArity(); // the caller passes a varargs array itself
        // the fill class knows the older mod's classes only as Object
        return h.asType(type);
    }
}
