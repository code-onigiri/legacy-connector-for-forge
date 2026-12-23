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
 *
 * <p>Each coremod set (one per Minecraft API flavour) has its own {@link Frames}: its launch class loader sees only that set's jars.
 * While a set runs, its frames are this thread's ({@link #within}); a class one set owns and another set's coremods also patch merges
 * through both loaders, the owner's first. One global loader, replaced by whichever set loaded last, merged a 1.7.10 mod's own classes
 * through the 1.12.2 loader in a pack with coremods of both versions: nothing was found, the lenient pass merged them to Object, and
 * DragonAPI, CoFH, Botania and the Solaris bootstrap failed to verify.</p>
 */
public class CompatClassWriter extends ClassWriter {
    private record Supertype(String superName, boolean isInterface) {}

    /** The classes a frame computation merges: launch class loaders (searched in order), the legacy hierarchy and a cache of supertypes. */
    public static final class Frames {
        private final List<ClassLoader> loaders;
        private final LegacyVersion hierarchy;
        private final Map<String, Supertype> supertypes = new ConcurrentHashMap<>();

        private Frames(List<ClassLoader> loaders, LegacyVersion hierarchy) {
            this.loaders = List.copyOf(loaders);
            this.hierarchy = hierarchy;
        }

        /** These frames, then {@code more}'s loaders: a class of this set that another set's coremods patch. */
        public Frames with(Frames more) {
            if (more == null || more == this) return this;
            List<ClassLoader> all = new ArrayList<>(loaders);
            for (ClassLoader l : more.loaders) if (!all.contains(l)) all.add(l);
            return new Frames(all, hierarchy);
        }
    }

    /** The frames of the coremod set that loaded last: used outside {@link #within} (a coremod class defined while its set loads). */
    private static volatile Frames global;
    private static final ThreadLocal<Frames> CURRENT = new ThreadLocal<>();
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

    /** The frames of a coremod set: its launch class loader and Minecraft version. Also this set's until another set loads (see {@link #within}). */
    static Frames framesLoader(ClassLoader loader, LegacyVersion hierarchy) {
        Frames frames = new Frames(List.of(loader), hierarchy == LegacyVersion.V1_12_2 ? LegacyVersion.V1_12_2 : LegacyVersion.V1_7_10);
        global = frames;
        return frames;
    }

    /** Runs {@code body} with {@code frames} as this thread's (null: as it is). */
    public static <T> T within(Frames frames, java.util.function.Supplier<T> body) {
        if (frames == null) return body.get();
        Frames before = CURRENT.get();
        CURRENT.set(frames);
        try {
            return body.get();
        } finally {
            if (before == null) CURRENT.remove();
            else CURRENT.set(before);
        }
    }

    /** This thread's frames set by {@link #within}, or null. */
    static Frames current() {
        return CURRENT.get();
    }

    private static Frames frames() {
        Frames f = CURRENT.get();
        return f != null ? f : global;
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
        Frames frames = frames();
        if (frames == null) return super.getCommonSuperClass(type1, type2);
        return commonSuperClass(frames, type1, type2);
    }

    private static String commonSuperClass(Frames frames, String type1, String type2) {
        if (type1.equals(type2)) return type1;
        Supertype s1 = supertype(frames, type1), s2 = supertype(frames, type2);
        if (s1.isInterface || s2.isInterface) return "java/lang/Object";
        List<String> chain = new ArrayList<>();
        for (String t = type1; t != null; t = supertype(frames, t).superName) chain.add(t);
        for (String t = type2; t != null; t = supertype(frames, t).superName) if (chain.contains(t)) return t;
        return "java/lang/Object";
    }

    /** The superclass of a type (null for Object), from the mods' class files, the legacy Minecraft hierarchy or the JDK. */
    private static Supertype supertype(Frames frames, String type) {
        Supertype known = frames.supertypes.get(type);
        if (known != null) return known;
        Supertype found = lookup(frames, type);
        if (found == null) {
            if (LENIENT.get()) return new Supertype("java/lang/Object", false);
            throw new TypeNotPresentException(type, null);
        }
        frames.supertypes.put(type, found);
        return found;
    }

    private static Supertype lookup(Frames frames, String type) {
        if (type.equals("java/lang/Object")) return new Supertype(null, false);
        // Minecraft, FML and Forge names: the legacy hierarchy (the loader's parents could answer with a host class of the same name)
        LegacyHierarchyData.Entry legacy = LegacyHierarchyData.forVersion(frames.hierarchy).get(type);
        if (legacy != null && LegacyVersion.isRelocatedRoot(type)) return new Supertype(legacy.superName(), (legacy.access() & Opcodes.ACC_INTERFACE) != 0);
        if (!type.startsWith("java/")) {
            for (ClassLoader loader : frames.loaders) {
                try (InputStream in = loader.getResourceAsStream(type + ".class")) {
                    if (in != null) {
                        ClassReader reader = new ClassReader(in);
                        return new Supertype(reader.getSuperName(), (reader.getAccess() & Opcodes.ACC_INTERFACE) != 0);
                    }
                } catch (IOException | RuntimeException ignored) {
                    // the next loader, then the hierarchy
                }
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

    /**
     * Whether a class whose frames a lenient pass computed verifies as the JVM would check it: a value merged to Object where the code
     * needs a class fails. A type nothing knows is taken as the JVM finds it at run time (any use of it passes), so only the merges the
     * lenient pass made up are checked. False when it does not: the caller then keeps the coremod's own frames.
     */
    static boolean lenientFramesVerify(byte[] bytes) {
        Frames frames = frames();
        if (frames == null) return true;
        org.objectweb.asm.tree.ClassNode node = new org.objectweb.asm.tree.ClassNode();
        new ClassReader(bytes).accept(node, 0);
        org.objectweb.asm.Type self = org.objectweb.asm.Type.getObjectType(node.name);
        org.objectweb.asm.Type superType = node.superName == null ? null : org.objectweb.asm.Type.getObjectType(node.superName);
        List<org.objectweb.asm.Type> interfaces = node.interfaces.stream().map(org.objectweb.asm.Type::getObjectType).toList();
        boolean isInterface = (node.access & Opcodes.ACC_INTERFACE) != 0;
        return lenient(() -> {
            for (org.objectweb.asm.tree.MethodNode m : node.methods) {
                if (m.instructions.size() == 0) continue;
                try {
                    new org.objectweb.asm.tree.analysis.Analyzer<>(new HierarchyVerifier(frames, self, superType, interfaces, isInterface)).analyze(node.name, m);
                } catch (org.objectweb.asm.tree.analysis.AnalyzerException | RuntimeException e) {
                    return false;
                }
            }
            return true;
        });
    }

    /** ASM's SimpleVerifier answering from {@link Frames}, merging as the lenient writer does. */
    private static final class HierarchyVerifier extends org.objectweb.asm.tree.analysis.SimpleVerifier {
        private static final org.objectweb.asm.Type OBJECT = org.objectweb.asm.Type.getObjectType("java/lang/Object");
        private final Frames frames;

        HierarchyVerifier(Frames frames, org.objectweb.asm.Type self, org.objectweb.asm.Type superType, List<org.objectweb.asm.Type> interfaces, boolean isInterface) {
            super(Opcodes.ASM9, self, superType, interfaces, isInterface);
            this.frames = frames;
        }

        private Supertype known(org.objectweb.asm.Type type) {
            try {
                return lookup(frames, type.getInternalName());
            } catch (RuntimeException | LinkageError e) {
                return null;
            }
        }

        @Override
        protected boolean isInterface(org.objectweb.asm.Type type) {
            Supertype s = type.getSort() == org.objectweb.asm.Type.OBJECT ? known(type) : null;
            return s != null && s.isInterface;
        }

        @Override
        protected org.objectweb.asm.Type getSuperClass(org.objectweb.asm.Type type) {
            if (type.getSort() != org.objectweb.asm.Type.OBJECT) return OBJECT;
            Supertype s = known(type);
            if (s == null) return OBJECT;
            return s.superName == null ? null : org.objectweb.asm.Type.getObjectType(s.superName);
        }

        @Override
        protected boolean isAssignableFrom(org.objectweb.asm.Type target, org.objectweb.asm.Type value) {
            if (target.equals(value)) return true;
            if (target.getSort() == org.objectweb.asm.Type.ARRAY) {
                if (value.getSort() != org.objectweb.asm.Type.ARRAY || value.getDimensions() != target.getDimensions()) return value.getSort() == org.objectweb.asm.Type.ARRAY
                        && value.getDimensions() > target.getDimensions() && target.getElementType().equals(OBJECT);
                org.objectweb.asm.Type t = target.getElementType(), v = value.getElementType();
                return t.getSort() == org.objectweb.asm.Type.OBJECT && v.getSort() == org.objectweb.asm.Type.OBJECT ? isAssignableFrom(t, v) : t.equals(v);
            }
            if (target.getSort() != org.objectweb.asm.Type.OBJECT) return false;
            String name = target.getInternalName();
            if (name.equals("java/lang/Object")) return true;
            if (value.getSort() == org.objectweb.asm.Type.ARRAY) return name.equals("java/lang/Cloneable") || name.equals("java/io/Serializable");
            if (value.getSort() != org.objectweb.asm.Type.OBJECT) return false;
            if (value.equals(OBJECT)) return false; // a merge made up as Object where the code needs a class
            Supertype t = known(target);
            if (t == null || t.isInterface) return true; // the JVM checks interfaces at the call; an unknown type is resolved at run time
            for (org.objectweb.asm.Type v = value; v != null; ) {
                if (v.equals(target)) return true;
                Supertype s = known(v);
                if (s == null) return true; // the value's own type, or one of its supertypes, is unknown here
                v = s.superName == null ? null : org.objectweb.asm.Type.getObjectType(s.superName);
            }
            return false;
        }

        @Override
        public org.objectweb.asm.tree.analysis.BasicValue merge(org.objectweb.asm.tree.analysis.BasicValue v, org.objectweb.asm.tree.analysis.BasicValue w) {
            org.objectweb.asm.Type a = v.getType(), b = w.getType();
            if (a != null && b != null && a.getSort() == org.objectweb.asm.Type.OBJECT && b.getSort() == org.objectweb.asm.Type.OBJECT && !a.equals(b)
                    && !"null".equals(a.getInternalName()) && !"null".equals(b.getInternalName())) {
                return newValue(org.objectweb.asm.Type.getObjectType(commonSuperClass(frames, a.getInternalName(), b.getInternalName())));
            }
            return super.merge(v, w);
        }
    }
}
