package dev.modding.legacyconnector.compat.jdk;

import java.lang.instrument.ClassFileTransformer;
import java.lang.instrument.Instrumentation;
import java.security.ProtectionDomain;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Java agent transformers that legacy coremods register ({@code ByteBuddyAgent.install().addTransformer(t, true)}: Solaris and other
 * "attach to the running VM" coremods). Under LaunchWrapper such a transformer saw the game's classes, which were the legacy mod's own world;
 * here the same call would hook every class the JVM loads for the rest of the session (the host game, NeoForge, the layer itself), which the
 * transformer was never written for: Solaris's transformer, loading classes from inside the hook, recursed until the stack overflowed and
 * took hooklib's coremods (ASJCore, Alfheim) down with it. The transformer is kept, scoped to the classes legacy coremod class loaders define
 * (the {@code LaunchClassLoader} stand-ins), with a reentrancy guard and its failures contained.
 */
public final class InstrumentationCompat {
    private static final Map<ClassFileTransformer, ClassFileTransformer> SCOPED = new ConcurrentHashMap<>();
    private static final ThreadLocal<Boolean> ACTIVE = ThreadLocal.withInitial(() -> false);

    private InstrumentationCompat() {}

    public static void addTransformer(Instrumentation instrumentation, ClassFileTransformer transformer, boolean canRetransform) {
        instrumentation.addTransformer(scoped(transformer), canRetransform);
    }

    public static void addTransformer(Instrumentation instrumentation, ClassFileTransformer transformer) {
        instrumentation.addTransformer(scoped(transformer));
    }

    public static boolean removeTransformer(Instrumentation instrumentation, ClassFileTransformer transformer) {
        ClassFileTransformer scoped = transformer == null ? null : SCOPED.remove(transformer);
        return instrumentation.removeTransformer(scoped != null ? scoped : transformer);
    }

    static ClassFileTransformer scoped(ClassFileTransformer transformer) {
        if (transformer == null) return null;
        return SCOPED.computeIfAbsent(transformer, t -> new ClassFileTransformer() {
            @Override
            public byte[] transform(ClassLoader loader, String className, Class<?> redefined, ProtectionDomain domain, byte[] bytes) {
                if (!isLegacyLoader(loader) || ACTIVE.get()) return null;
                ACTIVE.set(true);
                try {
                    return t.transform(loader, className, redefined, domain, bytes);
                } catch (Throwable e) {
                    return null; // as the JVM does for a throwing transformer: the class stays as it is
                } finally {
                    ACTIVE.set(false);
                }
            }
        });
    }

    /** A class loader of the legacy coremod environment: the {@code LaunchClassLoader} / {@code RelaunchClassLoader} stand-ins or a subclass. */
    static boolean isLegacyLoader(ClassLoader loader) {
        for (Class<?> c = loader == null ? null : loader.getClass(); c != null && c != Object.class; c = c.getSuperclass()) {
            String n = c.getName();
            if (n.equals("net.minecraft.launchwrapper.LaunchClassLoader") || n.equals("cpw.mods.fml.relauncher.RelaunchClassLoader")) return true;
        }
        return false;
    }
}
