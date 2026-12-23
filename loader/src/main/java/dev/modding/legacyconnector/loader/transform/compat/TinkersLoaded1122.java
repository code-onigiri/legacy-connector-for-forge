package dev.modding.legacyconnector.loader.transform.compat;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import dev.modding.legacyconnector.loader.LegacyJar;
import dev.modding.legacyconnector.loader.LegacyVersion;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.LdcInsnNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;
import org.objectweb.asm.tree.TypeInsnNode;

/**
 * MOD-SPECIFIC (Tinkers' Construct 1.12.2 add-ons beside Tinkers' Construct 1.7.10): which 1.12.2 mods get a yes to {@code isModLoaded("tconstruct")}.
 * The 1.12.2 jar is only a class library then and its content does not exist, so the general answer is no. A mod whose Tinkers code works with what
 * the runtime's {@code compat.tinkers} passes on to 1.7.10 gets a yes, decided from its classes alone:
 * <ul>
 * <li>every Tinkers class, method and field it names is in the library;</li>
 * <li>it reads no static field that only the running 1.12.2 mod fills (its blocks, items and tools);</li>
 * <li>it makes no block, tile entity or container out of the 1.12.2 mod's own;</li>
 * <li>it calls something that reaches 1.7.10: the registry, or the helpers that read a tool.</li>
 * </ul>
 * Only that jar's own calls are changed; every other mod keeps the general answer. One report line per mod that asks.
 */
public final class TinkersLoaded1122 {
    static final String ANSWER = "dev/modding/legacyconnector/compat/tinkers/Tinkers1122On1710";
    private static final String LOADER = "net/minecraftforge/fml/common/Loader", TINKERS = "slimeknights/tconstruct/", MANTLE = "slimeknights/mantle/";
    private static final String MODIFIERS = TINKERS + "tools/TinkerModifiers", TOOLS = TINKERS + "tools/TinkerTools", FLUIDS = TINKERS + "shared/TinkerFluids";
    /** Fields the runtime fills itself ({@code Tinkers1122On1710}, {@code ToolStandIns1122}, {@code Traits1122On1710}), beside those of {@link #runs}. */
    private static final Set<String> FILLED = Set.of(TINKERS + "smeltery/TinkerSmeltery.castIngot", TINKERS + "smeltery/TinkerSmeltery.castNugget",
            TINKERS + "smeltery/TinkerSmeltery.castGem", TOOLS + ".pattern", TOOLS + ".proxy", TINKERS + "tools/ranged/TinkerRangedWeapons.proxy");
    /** What reaches 1.7.10, or reads a 1.7.10 tool. */
    private static final Set<String> CARRIED = Set.of(TINKERS + "library/TinkerRegistry", TINKERS + "library/utils/ToolHelper", TINKERS + "library/utils/TinkerUtil",
            TINKERS + "library/utils/TagUtil");

    private static volatile List<Path> library = List.of();

    private TinkersLoaded1122() {}

    /** @param replaced a native Tinkers runs instead of the 1.7.10 one: it answers for itself */
    public static void prepare(List<LegacyJar> jars, boolean replaced) {
        boolean old = !replaced && jars.stream().anyMatch(j -> j.version == LegacyVersion.V1_7_10 && j.mods.stream().anyMatch(m -> m.modernId().equals("tconstruct")));
        List<Path> found = new ArrayList<>();
        if (old) for (LegacyJar j : jars) {
            if (j.version == LegacyVersion.V1_12_2 && !j.hasMods() && j.versionEvidence.startsWith("original API classes")) found.add(j.existing());
        }
        library = List.copyOf(found);
    }

    /** Judges the jar and changes its calls when the answer is yes. @param classes the jar's classes by name, as they are in it @return report lines */
    public static List<String> apply(LegacyJar jar, Map<String, byte[]> classes) {
        List<Path> jars = library;
        if (jars.isEmpty() || jar.version != LegacyVersion.V1_12_2 || !jar.hasMods()) return List.of();
        try (Library lib = new Library(jars)) {
            if (lib.get(TINKERS + "library/TinkerRegistry") == null) return List.of();
            return apply(classes, lib);
        } catch (IOException e) {
            return List.of();
        }
    }

    static List<String> apply(Map<String, byte[]> classes, Library lib) {
        Map<String, ClassNode> nodes = new HashMap<>();
        Set<String> asking = new HashSet<>();
        boolean asks = false;
        for (var e : classes.entrySet()) {
            String text = new String(e.getValue(), StandardCharsets.ISO_8859_1);
            boolean loader = text.contains("isModLoaded") && text.contains(LOADER);
            if (!loader && !text.contains("slimeknights/")) continue;
            ClassNode node = new ClassNode();
            try {
                new ClassReader(e.getValue()).accept(node, 0);
            } catch (RuntimeException unreadable) {
                continue;
            }
            nodes.put(e.getKey(), node);
            if (!loader) continue;
            asking.add(e.getKey());
            asks |= names(node);
        }
        if (!asks) return List.of();
        String why = refusal(nodes.values(), lib);
        if (why != null) return List.of("Tinkers' Construct 1.7.10 does not count as loaded for this mod's 1.12.2 integration: " + why);
        for (String name : asking) {
            ClassNode node = nodes.get(name);
            boolean changed = false;
            for (MethodNode m : node.methods) {
                for (AbstractInsnNode insn : m.instructions) {
                    if (!(insn instanceof MethodInsnNode call) || !question(call)) continue;
                    call.owner = ANSWER;
                    changed = true;
                }
            }
            if (!changed) continue;
            ClassWriter out = new ClassWriter(0);
            node.accept(out);
            classes.put(name, out.toByteArray());
        }
        return List.of("Tinkers' Construct 1.7.10 counts as loaded for this mod: its 1.12.2 integration links, and what it registers or reads reaches 1.7.10's tools and smeltery");
    }

    private static boolean question(MethodInsnNode call) {
        return call.getOpcode() == Opcodes.INVOKESTATIC && call.owner.equals(LOADER) && call.name.equals("isModLoaded") && call.desc.equals("(Ljava/lang/String;)Z");
    }

    /** The class holds the id as a constant. */
    private static boolean names(ClassNode node) {
        for (FieldNode f : node.fields) if ("tconstruct".equals(f.value)) return true;
        for (MethodNode m : node.methods) for (AbstractInsnNode insn : m.instructions) if (insn instanceof LdcInsnNode l && "tconstruct".equals(l.cst)) return true;
        return false;
    }

    /** Why the mod's Tinkers code would not work, or null when it would. */
    private static String refusal(Iterable<ClassNode> nodes, Library lib) {
        boolean named = false, carried = false;
        TreeSet<String> missing = new TreeSet<>(), empty = new TreeSet<>(), stations = new TreeSet<>();
        for (ClassNode node : nodes) {
            List<String> types = new ArrayList<>(node.interfaces);
            if (node.superName != null) {
                types.add(node.superName);
                if (station(node.superName, lib)) stations.add(node.superName);
            }
            for (FieldNode f : node.fields) type(Type.getType(f.desc), types);
            for (MethodNode m : node.methods) {
                method(m.desc, types);
                for (AbstractInsnNode insn : m.instructions) {
                    if (insn instanceof TypeInsnNode t) {
                        type(Type.getObjectType(t.desc), types);
                        if (t.getOpcode() == Opcodes.NEW && station(t.desc, lib)) stations.add(t.desc);
                    } else if (insn instanceof LdcInsnNode l && l.cst instanceof Type t) {
                        if (t.getSort() == Type.METHOD) method(t.getDescriptor(), types);
                        else type(t, types);
                    } else if (insn instanceof MethodInsnNode c) {
                        type(Type.getObjectType(c.owner), types);
                        method(c.desc, types);
                        if (CARRIED.contains(c.owner)) carried = true;
                        if (ours(c.owner) && c.owner.charAt(0) != '[' && lib.get(c.owner) != null && !lib.has(c.owner, c.name + c.desc, true)) missing.add(c.owner + "." + c.name);
                    } else if (insn instanceof FieldInsnNode f) {
                        type(Type.getObjectType(f.owner), types);
                        type(Type.getType(f.desc), types);
                        if (!ours(f.owner) || lib.get(f.owner) == null) continue;
                        if (!lib.has(f.owner, f.name + ":" + f.desc, false)) missing.add(f.owner + "." + f.name);
                        else if (f.getOpcode() == Opcodes.GETSTATIC && !lib.filled(f.owner, f.name)) empty.add(f.owner + "." + f.name);
                    }
                }
            }
            for (String t : types) {
                if (!ours(t)) continue;
                named |= t.startsWith(TINKERS);
                if (lib.get(t) == null) missing.add(t);
            }
        }
        if (!named) return "it asks, but uses none of its classes, so it could only look for the 1.12.2 blocks and items";
        if (!missing.isEmpty()) return shown(missing) + " is not in the 1.12.2 jar";
        if (!stations.isEmpty()) return "it builds on " + shown(stations) + ", a part of the 1.12.2 mod's own blocks";
        if (!empty.isEmpty()) return "it reads " + shown(empty) + ", which only the running 1.12.2 mod has";
        if (!carried) return "it uses nothing that reaches 1.7.10's tools or smeltery";
        return null;
    }

    private static String shown(TreeSet<String> names) {
        String first = names.first();
        int dot = first.lastIndexOf('/');
        return first.substring(dot + 1) + (names.size() > 1 ? " (and " + (names.size() - 1) + " more)" : "");
    }

    private static boolean ours(String type) {
        return type.startsWith(TINKERS) || type.startsWith(MANTLE);
    }

    /** A block, tile entity, container or screen of the 1.12.2 mod's content (an interface of theirs is harmless). */
    private static boolean station(String type, Library lib) {
        if (!type.startsWith(TINKERS) || type.startsWith(TINKERS + "library/")) return false;
        if (type.endsWith("/BlockMolten") || type.endsWith("/BlockTinkerFluid")) return false; // the block of a fluid, which add-ons make for their own
        if (!type.contains("/block/") && !type.contains("/tileentity/") && !type.contains("/inventory/")) return false;
        ClassNode node = lib.get(type);
        return node != null && (node.access & Opcodes.ACC_INTERFACE) == 0;
    }

    private static void method(String desc, List<String> out) {
        type(Type.getReturnType(desc), out);
        for (Type t : Type.getArgumentTypes(desc)) type(t, out);
    }

    private static void type(Type t, List<String> out) {
        if (t.getSort() == Type.ARRAY) t = t.getElementType();
        if (t.getSort() == Type.OBJECT) out.add(t.getInternalName());
    }

    /** The 1.12.2 library's classes, read when asked for. */
    static final class Library implements AutoCloseable {
        private final List<ZipFile> zips = new ArrayList<>();
        private final Map<String, ClassNode> read = new HashMap<>();
        private final Map<String, Set<String>> set = new HashMap<>();

        Library(List<Path> jars) throws IOException {
            for (Path p : jars) zips.add(new ZipFile(p.toFile()));
        }

        /** For tests. */
        Library(ClassNode... nodes) {
            for (ClassNode n : nodes) read.put(n.name, n);
        }

        ClassNode get(String name) {
            if (read.containsKey(name)) return read.get(name);
            ClassNode node = null;
            for (ZipFile zip : zips) {
                ZipEntry e = zip.getEntry(name + ".class");
                if (e == null) continue;
                try (var in = zip.getInputStream(e)) {
                    node = new ClassNode();
                    new ClassReader(in.readAllBytes()).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
                    break;
                } catch (IOException | RuntimeException unreadable) {
                    node = null;
                }
            }
            read.put(name, node);
            return node;
        }

        /** Whether the class or a parent has the member; a parent outside the library may have it, which is not judged here. */
        boolean has(String owner, String member, boolean method) {
            ClassNode node = get(owner);
            if (node == null) return !ours(owner) && !owner.equals("java/lang/Object");
            if (method) {
                for (MethodNode m : node.methods) if ((m.name + m.desc).equals(member)) return true;
            } else {
                for (FieldNode f : node.fields) if ((f.name + ":" + f.desc).equals(member)) return true;
            }
            for (String i : node.interfaces) if (has(i, member, method)) return true;
            if (node.superName == null) return false;
            if (node.superName.equals("java/lang/Object")) return method && object(member);
            return has(node.superName, member, method);
        }

        private static boolean object(String member) {
            return List.of("getClass()", "hashCode()", "equals(", "toString()", "notify", "wait(", "clone()", "<init>()").stream().anyMatch(member::startsWith);
        }

        /** Whether a static field of a content class holds something although the 1.12.2 mod does not run. */
        boolean filled(String owner, String name) {
            String simple = owner.substring(owner.lastIndexOf('/') + 1);
            if (!simple.startsWith("Tinker") || owner.startsWith(TINKERS + "library/")) return true;
            if (owner.equals(FLUIDS) && !name.equals("proxy") || FILLED.contains(owner + "." + name)) return true;
            return set.computeIfAbsent(owner, this::runs).contains(name);
        }

        /** The fields set without the mod running: constants, and what the two registration methods the runtime calls set. */
        private Set<String> runs(String owner) {
            Set<String> out = new HashSet<>();
            ClassNode node = get(owner);
            for (FieldNode f : node.fields) if (f.value != null || Type.getType(f.desc).getSort() < Type.ARRAY) out.add(f.name);
            for (MethodNode m : node.methods) {
                if (!m.name.equals("<clinit>") && !(owner.equals(MODIFIERS) && m.name.equals("registerModifiers")) && !(owner.equals(TOOLS) && m.name.equals("registerToolParts"))) continue;
                for (AbstractInsnNode insn : m.instructions) if (insn instanceof FieldInsnNode f && f.getOpcode() == Opcodes.PUTSTATIC && f.owner.equals(owner)) out.add(f.name);
            }
            return out;
        }

        @Override
        public void close() throws IOException {
            for (ZipFile z : zips) z.close();
        }
    }
}
