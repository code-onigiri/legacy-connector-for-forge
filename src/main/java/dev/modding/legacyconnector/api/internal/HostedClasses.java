package dev.modding.legacyconnector.api.internal;

import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import dev.modding.legacyconnector.api.LegacyVersion;

/** Implementation of {@code LegacyApi.minecraftClass}: legacy Minecraft/Forge class names to the classes the layer hosts them as. */
public final class HostedClasses {
    private static final Map<String, Class<?>> CACHE = new ConcurrentHashMap<>();

    private HostedClasses() {}

    public static Optional<Class<?>> find(LegacyVersion version, String className) {
        if (version == null || className == null || className.isEmpty()) return Optional.empty();
        String[] prefixes = switch (version) {
            // the 1.6.4 forward layer (ModLoader, BaseMod, ...) first, then the 1.7.10 shim it sits on
            case V1_6_4, V1_5_2, V1_4_7, V1_2_5 -> new String[] {"legacyconnector.v1_6_4.", "legacyconnector.v1_7_10."};
            case V1_7_10, V1_7_2 -> new String[] {"legacyconnector.v1_7_10."};
            case V1_12_2, V1_11_2 -> new String[] {"legacyconnector.v1_12_2."};
            case VB1_7_3 -> new String[] {"legacyconnector.vb1_7_3."};
            // Forge 1.20.1 classes NeoForge lacks are facades; Minecraft classes are the modern ones
            case V1_20_1 -> new String[] {"legacyconnector.v1_20_1.", ""};
        };
        for (String prefix : prefixes) {
            // only hits are kept: a class the layer synthesizes later in loading is found on a later call
            Class<?> hit = CACHE.get(prefix + className);
            if (hit == null) {
                hit = load(prefix + className).orElse(null);
                if (hit != null) CACHE.put(prefix + className, hit);
            }
            if (hit != null) return Optional.of(hit);
        }
        return Optional.empty();
    }

    private static Optional<Class<?>> load(String name) {
        for (ClassLoader cl : new ClassLoader[] {HostedClasses.class.getClassLoader(), Thread.currentThread().getContextClassLoader()}) {
            if (cl == null) continue;
            try {
                return Optional.of(Class.forName(name, false, cl));
            } catch (ClassNotFoundException | LinkageError e) {
                // try the next loader
            }
        }
        return Optional.empty();
    }
}
