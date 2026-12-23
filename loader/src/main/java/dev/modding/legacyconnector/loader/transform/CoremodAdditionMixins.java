package dev.modding.legacyconnector.loader.transform;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Predicate;
import dev.modding.legacyconnector.loader.LegacyJar;
import dev.modding.legacyconnector.loader.LegacyVersion;
import dev.modding.legacyconnector.loader.mapping.McpMappings;
import dev.modding.legacyconnector.loader.shim.ShimIndex;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.AnnotationNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.InsnList;
import org.objectweb.asm.tree.InvokeDynamicInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Applies what a legacy coremod added to a Minecraft class (an interface, the fields behind it and their accessors: {@link CoremodHookDiscovery#additions})
 * the way a modern mod would: as a mixin on the shim class. The mixin is generated in legacy names into the jar that owns the added interface, before that
 * jar is translated, so it is relocated and renamed like the mod's own classes; the jar's generated {@code neoforge.mods.toml} registers its config.
 *
 * <p>The added methods keep the transformer's bodies. Their reads and writes of an added field go to the run time's {@code CoremodFields} (over {@code CoremodState}) instead of a field
 * of the shim object: shim views of a game object are not all stable (a chunk view is made per lookup), the state is kept per game object.
 *
 * <p>A class that got added methods but no interface gets a mixin with just those methods, in the jar of the transformer that added them (see
 * {@code mixin}). Limits: static members and constructors are not added (no local example: tools/dev/agent-tasks/coremod-structural-additions.md); a class whose
 * additions include an interface that no jar with mods owns is left alone.
 */
public final class CoremodAdditionMixins {
    static final String PACKAGE = "mcc_coremod/";
    /** The run time's per-object state of added fields (over {@code CoremodState}, with initialisers and reflection). */
    static final String STATE = CoremodAddedFields.FIELDS;
    private static final String MIXIN_DESC = "Lorg/spongepowered/asm/mixin/Mixin;";
    /** Minecraft version -> the changes its coremods' transformers make to that Minecraft's classes (this start's scan; absent on cache hits, which need none). */
    private static final Map<String, List<CoremodHookScan.Change>> CHANGES = new ConcurrentHashMap<>();

    private CoremodAdditionMixins() {}

    static void record(String mc, List<CoremodHookScan.Change> changes) {
        INTERFACE_ADDED.clear();
        CHANGES.put(mc, List.copyOf(changes));
    }

    /** Linked owner -> the methods (name + linked descriptor) coremods added to it beside an added interface; built on first ask, dropped by clear(). */
    private static final Map<String, Set<String>> INTERFACE_ADDED = new ConcurrentHashMap<>();

    /**
     * Whether a coremod of this start added this public instance method to the Minecraft class {@code owner} (linked names) together with an interface:
     * the mixin of the jar that owns the interface ({@link #addTo}) adds it to the shim class, so a call from any jar of the set links to it (Smart Moving
     * 1.6.4 calls Player API's {@code getMcField} accessor on the client player class itself, not through Player API's interface).
     */
    static boolean addedThroughInterface(String owner, String nameAndDesc) {
        if (CHANGES.isEmpty()) return false;
        return INTERFACE_ADDED.computeIfAbsent(owner, CoremodAdditionMixins::interfaceAdded).contains(nameAndDesc);
    }

    private static Set<String> interfaceAdded(String owner) {
        Set<String> out = new HashSet<>();
        for (var e : CHANGES.entrySet()) {
            LegacyVersion version = null;
            for (LegacyVersion v : LegacyVersion.values()) if (v.id().equals(e.getKey())) version = v;
            if (version == null) continue;
            List<String> prefixes = version.linkPrefix().equals(version.shimPrefix()) ? List.of(version.shimPrefix()) : List.of(version.shimPrefix(), version.linkPrefix());
            String legacy = null;
            for (String prefix : prefixes) if (owner.startsWith(prefix)) legacy = owner.substring(prefix.length());
            if (legacy == null) continue;
            for (CoremodHookScan.Change c : e.getValue()) {
                if (!c.before().name.equals(legacy) || c.before().interfaces.containsAll(c.after().interfaces)) continue;
                Set<String> old = new HashSet<>();
                for (MethodNode m : c.before().methods) old.add(m.name + m.desc);
                for (MethodNode m : c.after().methods) {
                    if (old.contains(m.name + m.desc) || m.name.startsWith("<") || (m.access & Opcodes.ACC_PUBLIC) == 0
                            || (m.access & (Opcodes.ACC_STATIC | Opcodes.ACC_ABSTRACT)) != 0) continue;
                    out.add(m.name + linked(m.desc, prefixes.get(prefixes.size() - 1)));
                }
            }
        }
        return out;
    }

    /** A descriptor in Minecraft's legacy names as the linked code spells it: its Minecraft classes under the shim prefix. */
    static String linked(String desc, String prefix) {
        return desc.replace("Lnet/minecraft/", "L" + prefix + "net/minecraft/");
    }

    /** Drops the recorded changes once every jar of the start is translated (they hold two ClassNodes per changed class). */
    public static void clear() {
        INTERFACE_ADDED.clear();
        CHANGES.clear();
        CoremodAddedFields.clear();
    }

    /** The changes the coremods of a Minecraft version make to its classes (this start's scan), or null. */
    static List<CoremodHookScan.Change> changes(String mc) {
        return CHANGES.get(mc);
    }

    private static String packageOf(LegacyJar jar) {
        return PACKAGE + "j" + Integer.toHexString(jar.fileName().hashCode()) + "/";
    }

    /**
     * Adds the mixin classes (legacy names) for the additions whose interface this jar owns, and for the methods this jar's own transformers added to a
     * class without adding an interface; returns how many.
     */
    static int addTo(LegacyJar jar, Map<String, byte[]> classes, ShimIndex shim) {
        List<CoremodHookScan.Change> changes = CHANGES.get(jar.version.id());
        if (changes == null || !jar.hasMods()) return 0;
        Map<String, ClassNode> mixins = new LinkedHashMap<>();
        Set<String> done = new HashSet<>();
        McpMappings mappings = McpMappings.forVersion(jar.version);
        for (CoremodHookScan.Change c : changes) {
            ClassNode mixin;
            try {
                String shimClass = shim != null && shim.contains(jar.version.shimPrefix() + c.before().name) ? jar.version.shimPrefix() + c.before().name
                        : jar.version.linkPrefix() + c.before().name;
                // a method the shim class declares under that name is the shim's own business (its legacy behaviour is implemented there)
                Predicate<String> shimHas = shim == null ? n -> false : n -> {
                    var info = shim.get(shimClass);
                    if (info == null) return false;
                    String prefix = mappings.method(n) + "(";
                    for (String key : info.methods.keySet()) if (key.startsWith(prefix)) return true;
                    return false;
                };
                boolean ownTransformer = classes.containsKey(c.transformer().replace('.', '/'));
                mixin = mixin(c.before(), c.after(), packageOf(jar), classes.keySet(), done, ownTransformer, shim == null || shim.contains(shimClass), shimHas);
            } catch (RuntimeException e) {
                continue; // an unreadable change: the class stays as the shim has it
            }
            if (mixin == null) continue;
            String name = mixin.name;
            for (int n = 2; mixins.containsKey(mixin.name); n++) mixin.name = name + n;
            mixins.put(mixin.name, mixin);
        }
        for (ClassNode mixin : mixins.values()) {
            ClassWriter writer = new ClassWriter(0);
            mixin.accept(writer);
            classes.put(mixin.name, writer.toByteArray());
        }
        return mixins.size();
    }

    /** The mixin for one change, or null when it adds nothing that can be applied; {@code done} keeps members already taken from another pass over the class. */
    static ClassNode mixin(ClassNode before, ClassNode after, String pkg, Set<String> jarClasses, Set<String> done) {
        return mixin(before, after, pkg, jarClasses, done, false, true, n -> false);
    }

    /**
     * {@code ownTransformer}: the change was made by a transformer of the jar being translated; then the added methods of a class that got no interface are
     * applied as well (a coremod that adds an override or a helper method that its own hooks or mod code call). {@code shimHasClass}: the shim has the class.
     * {@code shimHas}: the shim class declares a method of that (SRG or legacy) name; such a method is left alone.
     */
    static ClassNode mixin(ClassNode before, ClassNode after, String pkg, Set<String> jarClasses, Set<String> done, boolean ownTransformer, boolean shimHasClass,
            Predicate<String> shimHas) {
        if (!shimHasClass) return null;
        List<String> interfaces = new ArrayList<>();
        boolean addedInterface = false;
        for (String i : after.interfaces) {
            if (before.interfaces.contains(i)) continue;
            addedInterface = true;
            if (jarClasses.contains(i) && done.add(before.name + " " + i)) interfaces.add(i);
        }
        boolean methodsOnly = interfaces.isEmpty() && ownTransformer && !addedInterface;
        if (interfaces.isEmpty() && !methodsOnly) return null;
        Set<String> oldFields = new HashSet<>();
        for (FieldNode f : before.fields) oldFields.add(f.name + ":" + f.desc);
        Set<String> added = new HashSet<>();
        for (FieldNode f : after.fields) {
            if (!oldFields.contains(f.name + ":" + f.desc) && (f.access & Opcodes.ACC_STATIC) == 0) added.add(f.name + ":" + f.desc);
        }
        Set<String> oldMethods = new HashSet<>();
        for (MethodNode m : before.methods) oldMethods.add(m.name + m.desc);

        ClassNode mixin = new ClassNode();
        // Mixin takes only an interface mixin for an interface target (a coremod that added a default method or a super interface to one): its added
        // methods stay public default methods, which interface mixins may carry from Java 8 on
        boolean targetInterface = (before.access & Opcodes.ACC_INTERFACE) != 0;
        mixin.version = targetInterface ? Opcodes.V1_8 : Opcodes.V1_6;
        mixin.access = targetInterface ? Opcodes.ACC_PUBLIC | Opcodes.ACC_ABSTRACT | Opcodes.ACC_INTERFACE
                : Opcodes.ACC_PUBLIC | Opcodes.ACC_ABSTRACT | Opcodes.ACC_SUPER;
        mixin.name = pkg + before.name.substring(before.name.lastIndexOf('/') + 1).replace('$', '_') + "Additions";
        mixin.superName = "java/lang/Object";
        mixin.interfaces.addAll(interfaces);
        AnnotationNode target = new AnnotationNode(MIXIN_DESC);
        target.values = new ArrayList<>(List.of("value", new ArrayList<>(List.of(Type.getObjectType(before.name)))));
        mixin.invisibleAnnotations = new ArrayList<>(List.of(target));
        for (MethodNode m : after.methods) {
            if (oldMethods.contains(m.name + m.desc) || m.name.startsWith("<") || (m.access & (Opcodes.ACC_STATIC | Opcodes.ACC_ABSTRACT)) != 0) continue;
            if (methodsOnly && shimHas.test(m.name)) continue;
            if (!done.add(before.name + " " + m.name + m.desc)) continue;
            MethodNode copy = new MethodNode((m.access & ~(Opcodes.ACC_FINAL | Opcodes.ACC_PRIVATE | Opcodes.ACC_PROTECTED)) | Opcodes.ACC_PUBLIC, m.name, m.desc, m.signature,
                    m.exceptions == null ? null : m.exceptions.toArray(new String[0]));
            m.accept(copy);
            state(copy.instructions, before.name, added);
            copy.maxStack += 2;
            for (AbstractInsnNode insn : copy.instructions) if (insn instanceof InvokeDynamicInsnNode && mixin.version < Opcodes.V1_8) mixin.version = Opcodes.V1_8;
            mixin.methods.add(copy);
        }
        if (methodsOnly && mixin.methods.isEmpty()) return null;
        return mixin;
    }

    /** A method of the transformed class as a public method of the mixin (added fields read through the per-object state). */
    private static MethodNode copy(MethodNode m, String owner, Set<String> added, ClassNode mixin) {
        MethodNode copy = new MethodNode((m.access & ~(Opcodes.ACC_FINAL | Opcodes.ACC_PRIVATE | Opcodes.ACC_PROTECTED)) | Opcodes.ACC_PUBLIC, m.name, m.desc, m.signature,
                m.exceptions == null ? null : m.exceptions.toArray(new String[0]));
        m.accept(copy);
        state(copy.instructions, owner, added);
        copy.maxStack += 2;
        for (AbstractInsnNode insn : copy.instructions) if (insn instanceof InvokeDynamicInsnNode && mixin.version < Opcodes.V1_8) mixin.version = Opcodes.V1_8;
        return copy;
    }

    /** Reads and writes of an added instance field become calls of the per-object state (the same calls as direct accesses elsewhere: {@link CoremodAddedFields}). */
    private static void state(InsnList code, String owner, Set<String> added) {
        for (AbstractInsnNode insn : code.toArray()) {
            if (!(insn instanceof FieldInsnNode f) || !f.owner.equals(owner) || !added.contains(f.name + ":" + f.desc)) continue;
            if (f.getOpcode() != Opcodes.GETFIELD && f.getOpcode() != Opcodes.PUTFIELD) continue;
            code.insert(insn, CoremodAddedFields.access(f, owner));
            code.remove(insn);
        }
    }

    /**
     * Makes the linker see what the generated mixins among {@code nodes} (this jar's own, already in the jar's names) add: each public instance method is
     * recorded on every target class, so the mod's calls of it link to the added method instead of a stub of a missing member (a coremod that adds
     * methods to vanilla containers and calls them from its own code). Returns how many methods were recorded.
     */
    static int registerAdded(java.util.Collection<ClassNode> nodes, Hierarchy hierarchy) {
        int n = 0;
        for (ClassNode node : nodes) {
            if (!node.name.startsWith(PACKAGE) || node.invisibleAnnotations == null) continue;
            List<String> targets = new ArrayList<>();
            for (AnnotationNode a : node.invisibleAnnotations) {
                if (!MIXIN_DESC.equals(a.desc) || a.values == null) continue;
                for (int i = 0; i + 1 < a.values.size(); i += 2) {
                    if (!"value".equals(a.values.get(i)) || !(a.values.get(i + 1) instanceof List<?> list)) continue;
                    for (Object t : list) if (t instanceof Type type) targets.add(type.getInternalName());
                }
            }
            for (MethodNode m : node.methods) {
                if (m.name.startsWith("<") || (m.access & Opcodes.ACC_STATIC) != 0 || (m.access & Opcodes.ACC_PUBLIC) == 0) continue;
                for (String target : targets) {
                    hierarchy.addMixinMethod(target, m.name + m.desc);
                    n++;
                }
            }
        }
        return n;
    }

    /** The mixin config of the generated classes among {@code translated} (class names of the translated jar), or null when the jar has none. */
    static byte[] config(LegacyJar jar, Set<String> translated) {
        String pkg = packageOf(jar);
        List<String> names = new ArrayList<>();
        for (String name : translated) if (name.startsWith(pkg)) names.add(name.substring(pkg.length()));
        if (names.isEmpty()) return null;
        StringBuilder json = new StringBuilder("{\"required\":false,\"minVersion\":\"0.8\",\"compatibilityLevel\":\"JAVA_8\",\"package\":\"");
        json.append(pkg.substring(0, pkg.length() - 1).replace('/', '.')).append("\",\"mixins\":[");
        for (int i = 0; i < names.size(); i++) json.append(i == 0 ? "" : ",").append('"').append(names.get(i)).append('"');
        json.append("],\"injectors\":{\"defaultRequire\":0}}");
        return json.toString().getBytes(StandardCharsets.UTF_8);
    }

    static String configName(LegacyJar jar) {
        return LegacyMixinConfigs.PREFIX + jar.fileName().replaceAll("(?i)\\.jar$", "").replaceAll("[^A-Za-z0-9_-]", "_") + ".coremod-additions.json";
    }
}
