package dev.modding.legacyconnector.loader.transform;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import dev.modding.legacyconnector.loader.LegacyJar;
import dev.modding.legacyconnector.loader.LegacyModDecl;
import dev.modding.legacyconnector.loader.LegacyVersion;
import org.objectweb.asm.ClassReader;
import org.objectweb.asm.Opcodes;
import org.objectweb.asm.Type;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.FieldInsnNode;
import org.objectweb.asm.tree.FieldNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/**
 * Which mods of other legacy versions each version's mods can work with. A mod's integration with another mod is written against that mod's
 * API; when the other mod is installed for another Minecraft version, the integration works if the API it calls is the same there (same classes,
 * members of the same names and arity; the game types in between are converted at run time, see {@code CrossVersionCalls}), and crashes if the
 * API was rewritten between the versions (an integration written for a library's 1.12.2 rewrite, given the library's 1.7.10 release). Every reference the jars of one version make to classes only
 * another version's jars hold is checked against those classes; a mod none of whose referenced members is missing counts as loaded for the
 * other version ({@code isModLoaded}, {@code @Optional}), the others stay absent for it, as before.
 * <p>
 * Also the owner index the call rewriting uses: for each class only one family's jars hold, that family. Results are cached per jar set.
 */
public final class CrossVersionFit {
    /** Bump when the result format or the rules change. */
    private static final String FORMAT = "cross-version-fit 4";

    /**
     * @param fit    {@code family:modId} pairs: the mod (of another family) counts as loaded for that family's mods
     * @param owners class (internal name) to the family whose jars alone hold it
     * @param notes  why some mods stay absent for a family (one example reference each)
     */
    /**
     * @param implemented the other versions' classes (as their jars name them) that some mod here extends or implements, with their parents
     * @param classes     the declarations of the classes one family alone holds
     * @param fills       per family, the API its add-ons get filled ({@link CrossFillTable})
     */
    public record Result(Set<String> fit, Map<String, LegacyVersion> owners, List<String> notes, Set<String> implemented, Classes classes,
            Map<LegacyVersion, CrossFillTable> fills) {
        public static final Result NONE = new Result(Set.of(), Map.of(), List.of(), Set.of(), new Classes(Map.of()), Map.of());

        /** What the rewritten calls of a translated jar depend on (part of its cache key). */
        public String fingerprint() {
            StringBuilder out = new StringBuilder().append(new java.util.TreeSet<>(fit)).append('|').append(new java.util.TreeSet<>(implemented)).append('|')
                    .append(new java.util.TreeMap<>(owners).hashCode());
            for (var e : new java.util.TreeMap<>(fills).entrySet()) out.append('|').append(e.getKey()).append('=').append(e.getValue().fingerprint());
            return out.toString();
        }
    }

    /** The declarations (no code) of the classes one family's jars alone hold, read from their jars when asked for. */
    public static final class Classes {
        private final Map<String, LegacyJar> jarOf;
        private final Map<String, java.util.Optional<ClassNode>> read = new java.util.concurrent.ConcurrentHashMap<>();

        Classes(Map<String, LegacyJar> jarOf) {
            this.jarOf = jarOf;
        }

        /** The jar that holds the class, or null. */
        public LegacyJar jarOf(String name) {
            return name == null ? null : jarOf.get(name);
        }

        /** The class as its jar holds it (game types as {@code net/minecraft/...}), or null. */
        public ClassNode get(String name) {
            if (name == null || !jarOf.containsKey(name)) return null;
            return read.computeIfAbsent(name, n -> {
                try (ZipFile zip = new ZipFile(jarOf.get(n).existing().toFile())) {
                    ZipEntry e = zip.getEntry(n + ".class");
                    if (e == null) return java.util.Optional.empty();
                    ClassNode node = new ClassNode();
                    try (InputStream in = zip.getInputStream(e)) {
                        new ClassReader(in.readAllBytes()).accept(node, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
                    }
                    return java.util.Optional.of(node);
                } catch (IOException | RuntimeException ex) {
                    return java.util.Optional.empty();
                }
            }).orElse(null);
        }

        /** The class and the mod classes it extends or implements, nearest first. */
        public List<ClassNode> withParents(String name) {
            List<ClassNode> out = new ArrayList<>();
            List<String> todo = new ArrayList<>();
            todo.add(name);
            Set<String> seen = new HashSet<>();
            for (int i = 0; i < todo.size(); i++) {
                if (todo.get(i) == null || !seen.add(todo.get(i))) continue;
                ClassNode n = get(todo.get(i));
                if (n == null) continue;
                out.add(n);
                todo.add(n.superName);
                todo.addAll(n.interfaces);
            }
            return out;
        }
    }

    private static Map<LegacyVersion, CrossFillTable> fills(Set<LegacyVersion> families, Map<String, LegacyVersion> owners, java.util.function.Supplier<InputStream> table) {
        Map<LegacyVersion, CrossFillTable> out = new EnumMap<>(LegacyVersion.class);
        for (LegacyVersion f : families) {
            try (InputStream in = table == null ? null : table.get()) {
                CrossFillTable t = CrossFillTable.forFamily(f, owners, in);
                if (!t.isEmpty()) out.put(f, t);
            } catch (IOException e) {
                throw new java.io.UncheckedIOException(e);
            }
        }
        return out;
    }

    private CrossVersionFit() {}

    public static Result compute(List<LegacyJar> jars, Path cacheDir) {
        return compute(jars, cacheDir, null);
    }

    /** @param table opens the runtime's {@code cross-fills.tsv} ({@link CrossFillTable}); null, or giving null, for none */
    public static Result compute(List<LegacyJar> jars, Path cacheDir, java.util.function.Supplier<InputStream> table) {
        Map<LegacyVersion, List<LegacyJar>> byFamily = new EnumMap<>(LegacyVersion.class);
        for (LegacyJar j : jars) if (j.version != null) byFamily.computeIfAbsent(j.version.family(), f -> new ArrayList<>()).add(j);
        if (byFamily.size() < 2) return Result.NONE;

        // class -> family, and class -> jar; a class two families hold is in a shared package (CrossVersionPackages gives each its own copy)
        Map<String, LegacyVersion> owners = new HashMap<>();
        Map<String, LegacyJar> jarOf = new HashMap<>();
        Set<String> shared = new HashSet<>();
        for (var e : byFamily.entrySet()) {
            for (LegacyJar j : e.getValue()) {
                for (String c : classNames(j)) {
                    LegacyVersion had = owners.putIfAbsent(c, e.getKey());
                    if (had == null) jarOf.put(c, j);
                    else if (had != e.getKey()) shared.add(c);
                }
            }
        }
        for (String c : shared) {
            owners.remove(c);
            jarOf.remove(c);
        }

        Map<LegacyVersion, CrossFillTable> fills = fills(byFamily.keySet(), owners, table);
        Classes classes = new Classes(jarOf);
        Set<String> implemented = new TreeSet<>();
        String key = key(byFamily, fills);
        Path cache = cacheDir == null ? null : cacheDir.resolve("cross-version-fit.txt");
        Result cached = read(cache, key, owners, classes, fills);
        if (cached != null) return cached;

        // per family: the other families' mod ids, and the ones some reference does not link to
        Map<LegacyVersion, Map<String, String>> unfit = new EnumMap<>(LegacyVersion.class);
        // mods a family's jars link to directly; only those can count as loaded (nothing linked = nothing checked)
        Map<LegacyVersion, Set<String>> linked = new EnumMap<>(LegacyVersion.class);
        Map<String, ClassShape> shapes = new HashMap<>();
        Map<LegacyVersion, List<LegacyJar>> byFamilyView = byFamily;
        Map<LegacyJar, ZipFile> open = new HashMap<>();
        // a bar in the early loading window: this reads every legacy class once, which takes a while for a big pack (cached afterwards)
        int total = 0;
        for (List<LegacyJar> l : byFamilyView.values()) total += l.size();
        Bar bar = new Bar(total);
        try {
            for (var e : byFamilyView.entrySet()) {
                LegacyVersion family = e.getKey();
                Map<String, String> bad = unfit.computeIfAbsent(family, f -> new LinkedHashMap<>());
                Set<String> used = linked.computeIfAbsent(family, f -> new HashSet<>());
                for (LegacyJar j : e.getValue()) {
                    bar.next(j.fileName());
                    scanJar(j, family, owners, jarOf, shapes, open, bad, used, classes, fills.getOrDefault(family, CrossFillTable.NONE), implemented);
                }
            }
        } finally {
            bar.close();
            for (ZipFile z : open.values()) {
                try {
                    z.close();
                } catch (IOException ignored) {
                    // read only
                }
            }
        }

        Set<String> fit = new TreeSet<>();
        List<String> notes = new ArrayList<>();
        for (LegacyVersion family : byFamily.keySet()) {
            Set<String> own = new HashSet<>();
            for (LegacyJar j : byFamily.get(family)) for (LegacyModDecl m : j.mods) own.add(m.legacyId.toLowerCase(Locale.ROOT));
            for (var other : byFamily.entrySet()) {
                if (other.getKey() == family) continue;
                for (LegacyJar j : other.getValue()) {
                    for (LegacyModDecl m : j.mods) {
                        String id = m.legacyId.toLowerCase(Locale.ROOT);
                        if (own.contains(id)) continue;
                        String why = unfit.get(family).get(id);
                        // a mod no code of this family links to stays absent: its code would only reach it by reflection or by
                        // assuming its own version's classes, and neither can be checked here
                        if (why == null && !linked.get(family).contains(id)) continue;
                        if (why == null) fit.add(family.id() + ":" + id);
                        else notes.add(family.id() + " mods do not see " + m.legacyId + " (" + other.getKey().id() + "): its API differs, " + why);
                    }
                }
            }
        }
        Result result = new Result(fit, owners, notes, implemented, classes, fills);
        write(cache, key, result);
        return result;
    }

    /**
     * The classes of hosted legacy jars (1.20.1 ones excluded: they are translated in place, so a native mod links to them as they are) that a native
     * 1.21.1 mod may call, by family ({@link NativeCrossCalls}). Unlike {@link #compute}, one legacy family is enough. A class two families hold, or one in
     * a package a native jar also defines ({@code natives}: such packages are relocated in the legacy jars, and the native mod's own copy answers), is left
     * out. So is a class outside the package roots of the jar's own mods (a bundled copy of another project's API or library, which the native mod
     * means as that project's own release), and one the game's class path already holds ({@code provided}). Nothing is judged for fit: whether the
     * native mod's calls link is found out when they are linked.
     */
    public static Result forNative(List<LegacyJar> jars, Set<String> nativePackages) {
        return forNative(jars, nativePackages, c -> false);
    }

    public static Result forNative(List<LegacyJar> jars, Set<String> nativePackages, java.util.function.Predicate<String> provided) {
        Map<String, LegacyVersion> owners = new HashMap<>();
        Map<String, LegacyJar> jarOf = new HashMap<>();
        Set<String> shared = new HashSet<>();
        for (LegacyJar j : jars) {
            if (j.version == null || j.version.family() == LegacyVersion.V1_20_1) continue;
            LegacyVersion family = j.version.family();
            List<String> roots = modRoots(j);
            for (String c : classNames(j)) {
                int slash = c.lastIndexOf('/');
                if (slash > 0 && nativePackages.contains(c.substring(0, slash))) continue;
                if (!roots.isEmpty() && roots.stream().noneMatch(c::startsWith)) continue;
                if (provided.test(c)) continue;
                LegacyVersion had = owners.putIfAbsent(c, family);
                if (had == null) jarOf.put(c, j);
                else if (had != family) shared.add(c);
            }
        }
        for (String c : shared) {
            owners.remove(c);
            jarOf.remove(c);
        }
        if (owners.isEmpty()) return Result.NONE;
        return new Result(Set.of(), owners, List.of(), Set.of(), new Classes(jarOf), Map.of());
    }

    /**
     * The package roots of a jar's own mods: the first two segments of each mod class's package ({@code li/cil/} for {@code li.cil.oc.OpenComputers}),
     * one for a one-segment package. Empty when the jar declares no mod class (a library jar: all of its classes are its own).
     */
    static List<String> modRoots(LegacyJar j) {
        List<String> out = new ArrayList<>();
        for (LegacyModDecl m : j.mods) {
            if (m.mainClass == null || m.mainClass.isBlank()) continue;
            String[] parts = m.mainClass.replace('.', '/').split("/");
            if (parts.length < 2) continue; // a class in the default package: no root to tell copies by
            int keep = Math.min(2, parts.length - 1);
            String root = String.join("/", java.util.Arrays.copyOf(parts, keep)) + "/";
            if (!out.contains(root)) out.add(root);
        }
        return out;
    }

    private static List<String> classNames(LegacyJar j) {
        List<String> out = new ArrayList<>();
        try (ZipFile zip = new ZipFile(j.existing().toFile())) {
            var en = zip.entries();
            while (en.hasMoreElements()) {
                String n = en.nextElement().getName();
                if (!n.endsWith(".class") || n.indexOf('/') <= 0 || n.startsWith("META-INF/")) continue;
                String c = n.substring(0, n.length() - ".class".length());
                if (!platform(c)) out.add(c);
            }
        } catch (IOException | RuntimeException e) {
            // unreadable: no classes
        }
        return out;
    }

    /** Game, loader and library packages some jars bundle copies of: never another version's mod classes (each version links its own). */
    private static final String[] PLATFORM = {"net/minecraft/", "net/minecraftforge/", "cpw/mods/", "java/", "javax/", "com/google/", "org/apache/", "scala/",
            "kotlin/", "org/objectweb/", "io/netty/", "org/lwjgl/", "paulscode/", "com/mojang/", "org/slf4j/", "it/unimi/", "org/spongepowered/", "gnu/trove/"};

    private static boolean platform(String c) {
        for (String p : PLATFORM) if (c.startsWith(p)) return true;
        return false;
    }

    /** Checks every reference a jar of {@code family} makes to a class of another family; missing members go to {@code bad} by the owning mod ids. */
    private static void scanJar(LegacyJar j, LegacyVersion family, Map<String, LegacyVersion> owners, Map<String, LegacyJar> jarOf,
            Map<String, ClassShape> shapes, Map<LegacyJar, ZipFile> open, Map<String, String> bad, Set<String> used, Classes classes, CrossFillTable fills,
            Set<String> implemented) {
        ZipFile zip = zip(j, open);
        if (zip == null) return;
        var en = zip.entries();
        while (en.hasMoreElements()) {
            ZipEntry entry = en.nextElement();
            if (!entry.getName().endsWith(".class")) continue;
            byte[] bytes;
            try (InputStream in = zip.getInputStream(entry)) {
                bytes = in.readAllBytes();
            } catch (IOException e) {
                continue;
            }
            ClassReader reader;
            try {
                reader = new ClassReader(bytes);
            } catch (RuntimeException e) {
                continue;
            }
            char[] buf = new char[Math.max(16, reader.getMaxStringLength())];
            // a class named in a string constant is reached by reflection: that mod stays absent unless every member asked for is there
            for (String reflected : reflectedForeign(reader, bytes, buf, family, owners)) {
                if (reflectionFits(reader, reflected, classes)) continue;
                LegacyJar target = jarOf.get(reflected);
                if (target == null) continue;
                for (LegacyModDecl mod : target.mods)
                    bad.putIfAbsent(mod.legacyId.toLowerCase(Locale.ROOT), reflected.replace('/', '.') + " is reached by reflection (from "
                            + entry.getName().replace(".class", "").replace('/', '.') + ")");
            }
            if (!referencesForeign(reader, bytes, buf, family, owners)) continue;
            ClassNode node = new ClassNode();
            try {
                reader.accept(node, ClassReader.SKIP_FRAMES | ClassReader.SKIP_DEBUG);
            } catch (RuntimeException e) {
                continue;
            }
            for (String parent : parents(node)) {
                if (foreign(parent, family, owners)) for (ClassNode p : classes.withParents(parent)) implemented.add(p.name);
            }
            for (MethodNode m : node.methods) {
                for (AbstractInsnNode insn : m.instructions) {
                    String owner, problem = null;
                    if (insn instanceof MethodInsnNode mi) {
                        owner = elementClass(mi.owner);
                        if (!foreign(owner, family, owners) || fills.classFor(owner) != null) continue;
                        if (!fills.fillsMember(owner, mi.name) && !folds(owner, mi, classes) && !hasMethod(owner, mi.name, Type.getArgumentTypes(mi.desc).length, mi.getOpcode() == Opcodes.INVOKESTATIC, jarOf, shapes, open))
                            problem = owner.replace('/', '.') + "." + mi.name + " with " + Type.getArgumentTypes(mi.desc).length + " parameter(s) is missing";
                    } else if (insn instanceof FieldInsnNode fi) {
                        owner = elementClass(fi.owner);
                        if (!foreign(owner, family, owners) || fills.classFor(owner) != null) continue;
                        if (!fills.fillsMember(owner, fi.name) && !hasField(owner, fi.name, jarOf, shapes, open)) problem = "field " + owner.replace('/', '.') + "." + fi.name + " is missing";
                    } else {
                        continue;
                    }
                    LegacyJar target = jarOf.get(owner);
                    if (target == null) continue;
                    for (LegacyModDecl mod : target.mods) used.add(mod.legacyId.toLowerCase(Locale.ROOT));
                    if (problem == null) continue;
                    for (LegacyModDecl mod : target.mods)
                        bad.putIfAbsent(mod.legacyId.toLowerCase(Locale.ROOT), problem + " (called from " + node.name.replace('/', '.') + ")");
                }
            }
        }
    }

    private static final Set<String> FINDERS = Set.of("getConstructor", "getDeclaredConstructor", "getMethod", "getDeclaredMethod", "getField", "getDeclaredField");

    /**
     * Whether every method that loads {@code owner} by name looks up only members it has, each in the plain shape a compiler writes
     * ({@code Class.forName("...").getX("name", A.class, B.class)}); anything else is unproven.
     */
    static boolean reflectionFits(ClassReader reader, String owner, Classes classes) {
        ClassNode node = new ClassNode();
        reader.accept(node, ClassReader.SKIP_FRAMES | ClassReader.SKIP_DEBUG);
        boolean found = false;
        for (MethodNode m : node.methods) {
            boolean here = false;
            for (AbstractInsnNode insn : m.instructions) {
                if (!(insn instanceof org.objectweb.asm.tree.LdcInsnNode ldc) || !(ldc.cst instanceof String s) || !s.replace('.', '/').equals(owner)) continue;
                AbstractInsnNode next = insn.getNext();
                if (!(next instanceof MethodInsnNode load) || !load.owner.equals("java/lang/Class") || !load.name.equals("forName") || !load.desc.startsWith("(Ljava/lang/String;)"))
                    return false;
                here = true;
            }
            if (!here) continue;
            boolean any = false;
            String name = null;
            StringBuilder types = new StringBuilder();
            boolean plain = false;
            for (AbstractInsnNode insn : m.instructions) {
                if (insn instanceof org.objectweb.asm.tree.LdcInsnNode ldc && ldc.cst instanceof String s) {
                    if (s.replace('.', '/').equals(owner)) {
                        types.setLength(0);
                        plain = true;
                    } else {
                        name = s;
                    }
                } else if (insn instanceof org.objectweb.asm.tree.LdcInsnNode ldc && ldc.cst instanceof Type t) {
                    types.append(t.getDescriptor());
                } else if (insn instanceof FieldInsnNode f && f.name.equals("TYPE") && f.owner.startsWith("java/lang/")) {
                    types.append(primitive(f.owner));
                } else if (insn instanceof MethodInsnNode mi && mi.owner.equals("java/lang/Class") && FINDERS.contains(mi.name)) {
                    if (!plain || !has(owner, mi.name, name, types.toString(), classes)) return false;
                    any = true;
                    types.setLength(0);
                    name = null;
                } else if (insn instanceof MethodInsnNode mi && mi.owner.equals("java/lang/Class") && mi.name.startsWith("getDeclared")) {
                    return false; // all members, then by position or type
                }
            }
            if (!any) return false;
            found = true;
        }
        return found;
    }

    private static boolean has(String owner, String finder, String name, String types, Classes classes) {
        if (finder.endsWith("Field")) return name != null && classes.withParents(owner).stream().anyMatch(c -> c.fields.stream().anyMatch(f -> f.name.equals(name)));
        boolean constructor = finder.endsWith("Constructor");
        if (!constructor && name == null) return false;
        String desc = "(" + types + ")V";
        for (ClassNode c : constructor ? java.util.stream.Stream.ofNullable(classes.get(owner)).toList() : classes.withParents(owner)) {
            for (MethodNode m : c.methods) {
                if (m.name.equals(constructor ? "<init>" : name) && (m.desc.startsWith("(" + types + ")") || CrossShape.fits(desc, m.desc))) return true;
            }
        }
        return false;
    }

    private static String primitive(String box) {
        return switch (box) {
            case "java/lang/Integer" -> "I";
            case "java/lang/Boolean" -> "Z";
            case "java/lang/Long" -> "J";
            case "java/lang/Float" -> "F";
            case "java/lang/Double" -> "D";
            case "java/lang/Byte" -> "B";
            case "java/lang/Short" -> "S";
            case "java/lang/Character" -> "C";
            default -> "V";
        };
    }

    private static List<String> parents(ClassNode node) {
        List<String> out = new ArrayList<>(node.interfaces);
        if (node.superName != null) out.add(node.superName);
        return out;
    }

    /** Whether the class has the method with the same parameters in its own version's shape (a position as three ints, ...). */
    private static boolean folds(String owner, MethodInsnNode call, Classes classes) {
        List<ClassNode> in = call.name.equals("<init>") ? java.util.stream.Stream.ofNullable(classes.get(owner)).toList() : classes.withParents(owner);
        for (ClassNode c : in) {
            for (MethodNode m : c.methods) {
                if (m.name.equals(call.name) && ((m.access & Opcodes.ACC_STATIC) != 0) == (call.getOpcode() == Opcodes.INVOKESTATIC) && CrossShape.fits(call.desc, m.desc)) return true;
            }
        }
        return false;
    }

    private static String elementClass(String owner) {
        if (!owner.startsWith("[")) return owner;
        Type t = Type.getType(owner).getElementType();
        return t.getSort() == Type.OBJECT ? t.getInternalName() : owner;
    }

    private static boolean foreign(String name, LegacyVersion family, Map<String, LegacyVersion> owners) {
        LegacyVersion v = owners.get(name);
        return v != null && v != family;
    }

    /** Whether the constant pool names a class only another family holds (cheap: no code is parsed). */
    private static boolean referencesForeign(ClassReader reader, byte[] bytes, char[] buf, LegacyVersion family, Map<String, LegacyVersion> owners) {
        for (int i = 1; i < reader.getItemCount(); i++) {
            int off = reader.getItem(i);
            if (off <= 0 || bytes[off - 1] != 7) continue; // CONSTANT_Class
            String n;
            try {
                n = reader.readUTF8(off, buf);
            } catch (RuntimeException e) {
                continue;
            }
            if (n != null && foreign(elementClass(n), family, owners)) return true;
        }
        return false;
    }

    /** Classes of another family named in string constants (dotted or slashed), as internal names. */
    private static List<String> reflectedForeign(ClassReader reader, byte[] bytes, char[] buf, LegacyVersion family, Map<String, LegacyVersion> owners) {
        List<String> out = null;
        for (int i = 1; i < reader.getItemCount(); i++) {
            int off = reader.getItem(i);
            if (off <= 0 || bytes[off - 1] != 8) continue; // CONSTANT_String
            String n;
            try {
                n = reader.readUTF8(off, buf);
            } catch (RuntimeException e) {
                continue;
            }
            if (n == null || n.isEmpty() || n.length() > 200 || n.indexOf(' ') >= 0) continue;
            String internal = n.replace('.', '/');
            if (!foreign(internal, family, owners)) continue;
            if (out == null) out = new ArrayList<>();
            out.add(internal);
        }
        return out == null ? List.of() : out;
    }

    // ---- the referenced side ----

    /** Methods (name -> arities, static ones marked) and fields of one class, plus its parents. */
    private record ClassShape(String superName, List<String> interfaces, Map<String, Set<String>> methods, Set<String> fields) {}

    private static ClassShape shape(String name, Map<String, LegacyJar> jarOf, Map<String, ClassShape> shapes, Map<LegacyJar, ZipFile> open) {
        if (shapes.containsKey(name)) return shapes.get(name);
        ClassShape out = null;
        LegacyJar j = jarOf.get(name);
        ZipFile zip = j == null ? null : zip(j, open);
        if (zip != null) {
            ZipEntry e = zip.getEntry(name + ".class");
            if (e != null) {
                try (InputStream in = zip.getInputStream(e)) {
                    ClassNode node = new ClassNode();
                    new ClassReader(in.readAllBytes()).accept(node, ClassReader.SKIP_CODE | ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
                    Map<String, Set<String>> methods = new HashMap<>();
                    for (MethodNode m : node.methods)
                        methods.computeIfAbsent(m.name, k -> new HashSet<>()).add(((m.access & Opcodes.ACC_STATIC) != 0 ? "s" : "") + Type.getArgumentTypes(m.desc).length);
                    Set<String> fields = new HashSet<>();
                    for (FieldNode f : node.fields) fields.add(f.name);
                    out = new ClassShape(node.superName, node.interfaces, methods, fields);
                } catch (IOException | RuntimeException ex) {
                    out = null;
                }
            }
        }
        shapes.put(name, out);
        return out;
    }

    /** True when found, or when an ancestor is not a mod class (Minecraft, a library: assumed to have it, absence is not proven). */
    private static boolean hasMethod(String owner, String name, int arity, boolean isStatic, Map<String, LegacyJar> jarOf, Map<String, ClassShape> shapes,
            Map<LegacyJar, ZipFile> open) {
        String want = (isStatic ? "s" : "") + arity;
        List<String> todo = new ArrayList<>(List.of(owner));
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < todo.size(); i++) {
            String c = todo.get(i);
            if (c == null || !seen.add(c)) continue;
            ClassShape s = shape(c, jarOf, shapes, open);
            if (s == null) return true;
            Set<String> arities = s.methods.get(name);
            if (arities != null && (arities.contains(want) || name.equals("<init>") && arities.contains(String.valueOf(arity)))) return true;
            if (name.equals("<init>")) return false; // constructors are not inherited
            todo.add(s.superName);
            todo.addAll(s.interfaces);
        }
        return false;
    }

    private static boolean hasField(String owner, String name, Map<String, LegacyJar> jarOf, Map<String, ClassShape> shapes, Map<LegacyJar, ZipFile> open) {
        List<String> todo = new ArrayList<>(List.of(owner));
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < todo.size(); i++) {
            String c = todo.get(i);
            if (c == null || !seen.add(c)) continue;
            ClassShape s = shape(c, jarOf, shapes, open);
            if (s == null) return true;
            if (s.fields.contains(name)) return true;
            todo.add(s.superName);
            todo.addAll(s.interfaces);
        }
        return false;
    }

    private static ZipFile zip(LegacyJar j, Map<LegacyJar, ZipFile> open) {
        if (open.containsKey(j)) return open.get(j);
        ZipFile z;
        try {
            z = new ZipFile(j.existing().toFile());
        } catch (IOException | RuntimeException e) {
            z = null;
        }
        open.put(j, z);
        return z;
    }

    /** The loading window's bar ("Checking legacy mods across versions (3/40): file.jar"); cosmetic, failures ignored. */
    private static final class Bar {
        private net.minecraftforge.fml.loading.progress.ProgressMeter meter;
        private final int total;
        private int done;

        Bar(int total) {
            this.total = total;
            try {
                meter = net.minecraftforge.fml.loading.progress.StartupNotificationManager.addProgressBar("Checking legacy mods across versions", total);
            } catch (RuntimeException | LinkageError e) {
                meter = null;
            }
        }

        void next(String file) {
            if (meter == null) return;
            try {
                if (done > 0) meter.increment();
                done++;
                meter.label("Checking legacy mods across versions (" + Math.min(done, total) + "/" + total + "): " + file);
            } catch (RuntimeException | LinkageError e) {
                meter = null;
            }
        }

        void close() {
            if (meter == null) return;
            try {
                meter.complete();
                net.minecraftforge.fml.loading.progress.StartupNotificationManager.popBar(meter);
            } catch (RuntimeException | LinkageError ignored) {
                // cosmetic
            }
            meter = null;
        }
    }

    // ---- cache ----

    private static String key(Map<LegacyVersion, List<LegacyJar>> byFamily, Map<LegacyVersion, CrossFillTable> fills) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            md.update(FORMAT.getBytes(StandardCharsets.UTF_8));
            List<String> lines = new ArrayList<>();
            fills.forEach((f, t) -> lines.add("fills " + f.id() + " " + t.fingerprint()));
            for (var e : byFamily.entrySet()) {
                for (LegacyJar j : e.getValue()) {
                    Path p = j.existing();
                    long size = -1, time = -1;
                    try {
                        size = Files.size(p);
                        time = Files.getLastModifiedTime(p).toMillis();
                    } catch (IOException | RuntimeException ignored) {
                        // keyed by name only
                    }
                    lines.add(e.getKey().id() + "|" + p.toAbsolutePath() + "|" + size + "|" + time);
                }
            }
            lines.sort(Comparator.naturalOrder());
            for (String l : lines) md.update((l + "\n").getBytes(StandardCharsets.UTF_8));
            return java.util.HexFormat.of().formatHex(md.digest());
        } catch (java.security.NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static Result read(Path cache, String key, Map<String, LegacyVersion> owners, Classes classes, Map<LegacyVersion, CrossFillTable> fills) {
        if (cache == null || !Files.isRegularFile(cache)) return null;
        try {
            List<String> lines = Files.readAllLines(cache, StandardCharsets.UTF_8);
            if (lines.isEmpty() || !lines.get(0).equals(key)) return null;
            Set<String> fit = new LinkedHashSet<>(), implemented = new TreeSet<>();
            List<String> notes = new ArrayList<>();
            for (String l : lines.subList(1, lines.size())) {
                if (l.startsWith("fit\t")) fit.add(l.substring(4));
                else if (l.startsWith("note\t")) notes.add(l.substring(5));
                else if (l.startsWith("implemented\t")) implemented.add(l.substring(12));
            }
            return new Result(fit, owners, notes, implemented, classes, fills);
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static void write(Path cache, String key, Result r) {
        if (cache == null) return;
        StringBuilder sb = new StringBuilder(key).append('\n');
        for (String f : r.fit) sb.append("fit\t").append(f).append('\n');
        for (String n : r.implemented) sb.append("implemented\t").append(n).append('\n');
        for (String n : r.notes) sb.append("note\t").append(n.replace('\n', ' ')).append('\n');
        try {
            Files.createDirectories(cache.getParent());
            Files.writeString(cache, sb.toString(), StandardCharsets.UTF_8);
        } catch (IOException | RuntimeException ignored) {
            // computed again next time
        }
    }
}
