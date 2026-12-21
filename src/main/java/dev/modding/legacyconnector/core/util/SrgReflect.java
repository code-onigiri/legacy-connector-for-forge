package dev.modding.legacyconnector.core.util;

import dev.modding.legacyconnector.compat.jdk.ReflectionCompat;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe, cached reflection lookup for Minecraft 1.20.1 classes across both development (Mojang/Parchment)
 * and production Forge (SRG {@code f_xxxxx_} / {@code m_xxxxx_}) runtime environments.
 */
public final class SrgReflect {
    private static final String TABLE_RESOURCE = "/META-INF/legacyconnector/srg-members.tsv";

    private static final Map<String, Map<String, String>> FIELD_SRG;
    private static final Map<String, Map<String, Set<String>>> METHOD_SRG;

    private record FieldKey(Class<?> owner, String name) {}
    private record MethodKey(Class<?> owner, String name, List<Class<?>> parameterTypes) {}

    private static final ConcurrentHashMap<FieldKey, Field> FIELD_CACHE = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<MethodKey, Method> METHOD_CACHE = new ConcurrentHashMap<>();

    static {
        Map<String, Map<String, String>> fields = new HashMap<>();
        Map<String, Map<String, Set<String>>> methods = new HashMap<>();
        try (InputStream in = SrgReflect.class.getResourceAsStream(TABLE_RESOURCE)) {
            if (in != null) {
                try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))) {
                    String line;
                    while ((line = reader.readLine()) != null) {
                        if (line.isEmpty() || line.charAt(0) == '#') continue;
                        String[] parts = line.split("\t");
                        if (parts.length < 4) continue;
                        String kind = parts[0];
                        String owner = parts[1];
                        String mojang = parts[2];
                        String srg = parts[3];
                        if ("F".equals(kind)) {
                            fields.computeIfAbsent(owner, k -> new HashMap<>()).put(mojang, srg);
                        } else if ("M".equals(kind)) {
                            methods.computeIfAbsent(owner, k -> new HashMap<>())
                                    .computeIfAbsent(mojang, k -> new LinkedHashSet<>())
                                    .add(srg);
                        }
                    }
                }
            }
        } catch (IOException ignored) {
        }
        FIELD_SRG = Collections.unmodifiableMap(fields);
        METHOD_SRG = Collections.unmodifiableMap(methods);
    }

    private SrgReflect() {}

    /**
     * Resolves and caches a field by Mojang (or SRG) name on {@code owner} or its superclasses,
     * automatically falling back to its Minecraft 1.20.1 SRG field name in production environments.
     */
    public static Field field(Class<?> owner, String name) throws NoSuchFieldException {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(name, "name");
        FieldKey key = new FieldKey(owner, name);
        Field cached = FIELD_CACHE.get(key);
        if (cached != null) return cached;

        Field found = findFieldHierarchy(owner, name);
        if (found == null) {
            throw new NoSuchFieldException(owner.getName() + "." + name);
        }
        makeAccessible(found);
        Field prev = FIELD_CACHE.putIfAbsent(key, found);
        return prev != null ? prev : found;
    }

    /**
     * Resolves and caches a method by Mojang (or SRG) name and exact parameter signature on {@code owner},
     * its superclasses, or implemented interfaces, automatically falling back to all candidate SRG method names.
     */
    public static Method method(Class<?> owner, String name, Class<?>... parameterTypes) throws NoSuchMethodException {
        Objects.requireNonNull(owner, "owner");
        Objects.requireNonNull(name, "name");
        Class<?>[] params = parameterTypes == null ? new Class<?>[0] : parameterTypes;
        MethodKey key = new MethodKey(owner, name, List.of(params));
        Method cached = METHOD_CACHE.get(key);
        if (cached != null) return cached;

        Method found = findMethodHierarchy(owner, name, params);
        if (found == null) {
            throw new NoSuchMethodException(owner.getName() + "." + name + Arrays.toString(params));
        }
        makeAccessible(found);
        Method prev = METHOD_CACHE.putIfAbsent(key, found);
        return prev != null ? prev : found;
    }

    /**
     * Returns {@code true} if {@code candidate} itself (not its superclasses) declares {@code mojangName}
     * (or any SRG alias mapped on {@code baseOwner}) with the exact {@code parameterTypes}.
     */
    public static boolean declaresMethod(Class<?> candidate, Class<?> baseOwner, String mojangName, Class<?>... parameterTypes) {
        Objects.requireNonNull(candidate, "candidate");
        Objects.requireNonNull(baseOwner, "baseOwner");
        Objects.requireNonNull(mojangName, "mojangName");
        Class<?>[] params = parameterTypes == null ? new Class<?>[0] : parameterTypes;
        try {
            candidate.getDeclaredMethod(mojangName, params);
            return true;
        } catch (NoSuchMethodException | LinkageError ignored) {
        }
        Map<String, Set<String>> map = METHOD_SRG.get(baseOwner.getName().replace('.', '/'));
        if (map != null) {
            Set<String> srgs = map.get(mojangName);
            if (srgs != null) {
                for (String srg : srgs) {
                    try {
                        candidate.getDeclaredMethod(srg, params);
                        return true;
                    } catch (NoSuchMethodException | LinkageError ignored) {
                    }
                }
            }
        }
        return false;
    }

    private static Field findFieldHierarchy(Class<?> owner, String name) {
        for (Class<?> c = owner; c != null; c = c.getSuperclass()) {
            try {
                return c.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
            }
            Map<String, String> map = FIELD_SRG.get(c.getName().replace('.', '/'));
            if (map != null) {
                String srg = map.get(name);
                if (srg != null && !srg.equals(name)) {
                    try {
                        return c.getDeclaredField(srg);
                    } catch (NoSuchFieldException ignored) {
                    }
                }
            }
        }
        return null;
    }

    private static Method findMethodHierarchy(Class<?> owner, String name, Class<?>[] params) {
        for (Class<?> c = owner; c != null; c = c.getSuperclass()) {
            Method m = findDeclaredMethod(c, name, params);
            if (m != null) return m;
        }
        for (Class<?> c = owner; c != null; c = c.getSuperclass()) {
            for (Class<?> iface : c.getInterfaces()) {
                Method m = findInterfaceMethod(iface, name, params);
                if (m != null) return m;
            }
        }
        return null;
    }

    private static Method findInterfaceMethod(Class<?> iface, String name, Class<?>[] params) {
        Method m = findDeclaredMethod(iface, name, params);
        if (m != null) return m;
        for (Class<?> parent : iface.getInterfaces()) {
            m = findInterfaceMethod(parent, name, params);
            if (m != null) return m;
        }
        return null;
    }

    private static Method findDeclaredMethod(Class<?> c, String name, Class<?>[] params) {
        try {
            return c.getDeclaredMethod(name, params);
        } catch (NoSuchMethodException ignored) {
        }
        Map<String, Set<String>> map = METHOD_SRG.get(c.getName().replace('.', '/'));
        if (map != null) {
            Set<String> srgs = map.get(name);
            if (srgs != null) {
                for (String srg : srgs) {
                    if (srg.equals(name)) continue;
                    try {
                        return c.getDeclaredMethod(srg, params);
                    } catch (NoSuchMethodException ignored) {
                    }
                }
            }
        }
        return null;
    }

    private static void makeAccessible(java.lang.reflect.AccessibleObject member) {
        try {
            member.setAccessible(true);
        } catch (RuntimeException e) {
            ReflectionCompat.setAccessible(member, true);
        }
    }
}
