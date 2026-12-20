package dev.modding.legacyconnector.loader.transform;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import dev.modding.legacyconnector.loader.LegacyVersion;
import dev.modding.legacyconnector.loader.synth.LegacyHierarchyData;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;

/**
 * Stand-in for {@link ClassWriter} in coremod classes written against ASM 5: they build methods on a writer that has not
 * been given a class yet and emit compressed frames, which ASM 9 rejects until a class version is known (it treats an
 * unset version as 1.0). The writer starts out as a modern class; the real {@code visit} replaces that.
 *
 * <p>Frame computation ({@code COMPUTE_FRAMES}) merges types: under LaunchWrapper ASM itself lived in the launch class loader and
 * saw Minecraft and every mod. Here ASM is the layer's, so the merge reads the legacy world as data: the mods' class files through
 * the coremods' stand-in launch class loader, Minecraft and Forge from the legacy hierarchy, the JDK from its own classes. Without it
 * ASJCore's packet completer failed on every packet class naming a Minecraft type ({@code TypeNotPresentException:
 * net/minecraft/util/IChatComponent}) and left Alfheim's packets without their constructors. A type nothing knows still throws, as
 * ASM does, so the coremod leaves that class as shipped rather than writing a wrong frame.</p>
 */
public class CompatClassWriter extends ClassWriter {
    private record Supertype(String superName, boolean isInterface) {}

    private static volatile ClassLoader framesLoader;
    private static volatile LegacyVersion framesHierarchy = LegacyVersion.V1_7_10;
    private static final Map<String, Supertype> SUPERTYPES = new ConcurrentHashMap<>();
    /** Set while a lenient pass computes frames: a type nothing knows counts as a direct subclass of Object instead of throwing. */
    private static final ThreadLocal<Boolean> LENIENT = ThreadLocal.withInitial(() -> false);

    /**
     * Runs the frame computation with unknown types merged to Object. The types nothing knows in a patched class are mostly the
     * layer's own and modern ones in shim classes (a coremod patching the hosted World), and they usually meet in a local slot javac
     * reused for another variable, where the merge result is never read: Object is then exactly right.
     */
    static <T> T lenient(java.util.function.Supplier<T> body) {
        LENIENT.set(true);
        try {
            return body.get();
        } finally {
            LENIENT.set(false);
        }
    }

    /** The class loader (the coremods' launch class loader) and Minecraft version whose classes frame computation merges. */
    static void framesLoader(ClassLoader loader, LegacyVersion hierarchy) {
        framesLoader = loader;
        framesHierarchy = hierarchy == LegacyVersion.V1_12_2 ? LegacyVersion.V1_12_2 : LegacyVersion.V1_7_10;
        SUPERTYPES.clear();
    }

    public CompatClassWriter(int flags) {
        super(flags);
        visit(Opcodes.V1_8, 0, "legacyconnector/Placeholder", null, "java/lang/Object", null);
    }

    public CompatClassWriter(ClassReader reader, int flags) {
        super(reader, flags);
    }

    @Override
    protected String getCommonSuperClass(String type1, String type2) {
        if (framesLoader == null) return super.getCommonSuperClass(type1, type2);
        if (type1.equals(type2)) return type1;
        Supertype s1 = supertype(type1), s2 = supertype(type2);
        if (s1.isInterface || s2.isInterface) return "java/lang/Object";
        List<String> chain = new ArrayList<>();
        for (String t = type1; t != null; t = supertype(t).superName) chain.add(t);
        for (String t = type2; t != null; t = supertype(t).superName) if (chain.contains(t)) return t;
        return "java/lang/Object";
    }

    /** The superclass of a type (null for Object), from the mods' class files, the legacy Minecraft hierarchy or the JDK. */
    private static Supertype supertype(String type) {
        Supertype known = SUPERTYPES.get(type);
        if (known != null) return known;
        Supertype found = lookup(type);
        if (found == null) {
            if (LENIENT.get()) return new Supertype("java/lang/Object", false);
            throw new TypeNotPresentException(type, null);
        }
        SUPERTYPES.put(type, found);
        return found;
    }

    private static Supertype lookup(String type) {
        if (type.equals("java/lang/Object")) return new Supertype(null, false);
        // Minecraft, FML and Forge names: the legacy hierarchy (the loader's parents could answer with a host class of the same name)
        LegacyHierarchyData.Entry legacy = LegacyHierarchyData.forVersion(framesHierarchy).get(type);
        if (legacy != null && LegacyVersion.isRelocatedRoot(type)) return new Supertype(legacy.superName(), (legacy.access() & Opcodes.ACC_INTERFACE) != 0);
        ClassLoader loader = framesLoader;
        if (loader != null && !type.startsWith("java/")) {
            try (InputStream in = loader.getResourceAsStream(type + ".class")) {
                if (in != null) {
                    ClassReader reader = new ClassReader(in);
                    return new Supertype(reader.getSuperName(), (reader.getAccess() & Opcodes.ACC_INTERFACE) != 0);
                }
            } catch (IOException | RuntimeException ignored) {
                // fall through to the hierarchy
            }
        }
        if (legacy != null) return new Supertype(legacy.superName(), (legacy.access() & Opcodes.ACC_INTERFACE) != 0);
        try {
            Class<?> c = Class.forName(type.replace('/', '.'), false, ClassLoader.getPlatformClassLoader());
            return new Supertype(c.getSuperclass() == null ? null : c.getSuperclass().getName().replace('.', '/'), c.isInterface());
        } catch (ClassNotFoundException | LinkageError e) {
            return null;
        }
    }
}
