package dev.modding.legacyconnector.core.worldgen;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.function.Supplier;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.WorldGenLevel;
import dev.modding.legacyconnector.core.LegacyModRecord;
import dev.modding.legacyconnector.core.LegacyMods;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * The structures inside legacy world generators. One generator ({@code IWorldGenerator}) usually builds several kinds of structure, each
 * by a class of its own: a {@code WorldGenerator} subclass (Thaumcraft's mounds and eldritch rings) or a {@code StructureComponent} the
 * generator places itself (Witchery's shacks, covens and wicker men). Every such class of a legacy mod is a modern structure of its own,
 * {@code <mod>:legacy/<class>} ({@link LegacyGeneratorStructure} with generator {@code class:<name>}), so {@code /locate structure} tells
 * them apart and {@code /place structure} can build one:
 *
 * <ul>
 *   <li>The classes come from the mods' own jars (FML's scan data: each class and the class it extends), followed up to the first legacy
 *       API class; a family ({@link Family}) says which API classes are structure bases (abstract classes and the base classes of
 *       trees, plants, ores and village houses are not). The ids exist before the generated data pack is built.</li>
 *   <li>A generator run that builds a structure ({@link LegacyGeneratorStructures}) is recorded under the outermost such class on the
 *       stack when it made its first block (one stack walk per run that builds), else under the generator's own id as before.</li>
 *   <li>{@code /place structure} ({@link LegacyPlace}) builds the class where the command stands, through the family.</li>
 * </ul>
 */
public final class LegacyStructureClasses {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Structures");
    private static final StackWalker STACK = StackWalker.getInstance();

    /** What a legacy API class a mod class extends makes of it. */
    public enum Kind {
        /** A world generator ({@code WorldGenerator}): built by {@code generate} at a position. */
        GENERATOR,
        /** A structure component the mod places itself: laid out by one of its constructors and built by {@code addComponentParts}. */
        COMPONENT
    }

    /** A legacy family (1.7.10 and the versions forwarded to it). */
    public interface Family {
        /** Whether the mod is of this family. */
        boolean owns(LegacyModRecord mod);

        /** The kind of a legacy API class (internal name) a mod class extends, or null: no structure base. */
        Kind kind(String apiClass);

        /** Builds the class at {@code pos} in a live level; false when it built nothing or could not be laid out. */
        boolean place(WorldGenLevel level, Class<?> type, Kind kind, BlockPos pos, long seed);
    }

    private static final List<Family> FAMILIES = new CopyOnWriteArrayList<>();
    /** Class name to structure id (read by every generator run that builds). */
    private static volatile Map<String, ResourceLocation> BY_CLASS = Map.of();
    private static final Map<String, Kind> KINDS = new java.util.concurrent.ConcurrentHashMap<>();
    private static final Map<String, Family> FAMILY_OF = new java.util.concurrent.ConcurrentHashMap<>();
    private static boolean scanned;
    private static final Map<String, ResourceLocation> FOUND = new TreeMap<>();

    private LegacyStructureClasses() {}

    public static void addFamily(Family family) {
        if (!FAMILIES.contains(family)) FAMILIES.add(family);
    }

    /** The structure class the current generator run is building (outermost on the stack), or null. */
    static ResourceLocation attribute() {
        Map<String, ResourceLocation> m = BY_CLASS;
        if (m.isEmpty()) return null;
        try {
            return STACK.walk(frames -> {
                ResourceLocation[] outermost = {null};
                frames.forEach(f -> {
                    ResourceLocation id = m.get(f.getClassName());
                    if (id != null) outermost[0] = id;
                });
                return outermost[0];
            });
        } catch (RuntimeException e) {
            return null;
        }
    }

    /**
     * Writes a structure, set and biome tag per legacy structure class (from {@link LegacyGeneratorStructures#contribute}, after the
     * generators' own ids). {@code write} writes one id for a generator string; {@code taken} says whether an id is used already.
     */
    static synchronized void contribute(java.util.function.Predicate<ResourceLocation> taken, java.util.function.BiConsumer<ResourceLocation, String> write) {
        if (!scanned) {
            scanned = true;
            try {
                scan(taken);
            } catch (RuntimeException | LinkageError e) {
                LOG.warn("Listing the structure classes of legacy mods failed: {}", e.toString());
            }
            Map<String, ResourceLocation> byClass = new HashMap<>();
            FOUND.forEach(byClass::put);
            BY_CLASS = Map.copyOf(byClass);
            if (!FOUND.isEmpty()) {
                List<String> ids = new ArrayList<>();
                for (ResourceLocation id : FOUND.values()) ids.add(id.toString());
                java.util.Collections.sort(ids);
                LOG.info("{} legacy structure class(es) are structures of their own (locatable where their generators build them, placeable with /place): {}",
                        ids.size(), String.join(", ", ids));
            }
        }
        FOUND.forEach((cls, id) -> write.accept(id, "class:" + cls));
    }

    private static void scan(java.util.function.Predicate<ResourceLocation> taken) {
        if (FAMILIES.isEmpty()) return;
        // every legacy jar's classes and their super classes (mods extend each other's classes), and the namespace of each jar's mod
        Map<String, String> parents = new HashMap<>();
        Map<String, String> namespaceOf = new HashMap<>();
        Map<String, Family> familyOf = new HashMap<>();
        Map<String, net.minecraftforge.forgespi.locating.IModFile> fileOf = new HashMap<>();
        java.util.Set<Object> seenFiles = new java.util.HashSet<>();
        for (LegacyModRecord mod : LegacyMods.all()) {
            Family family = null;
            for (Family f : FAMILIES) if (f.owns(mod)) family = f;
            if (family == null || mod.container == null) continue;
            var file = mod.container.getModInfo().getOwningFile().getFile();
            if (!seenFiles.add(file)) continue;
            String ns = namespace(mod.legacyId);
            for (var data : file.getScanResult().getClasses()) {
                String name = data.clazz().getInternalName();
                if (name.startsWith("legacyconnector/") || name.startsWith("dev/modding/legacyconnector/") || name.startsWith("net/minecraft/")) continue;
                if (data.parent() != null) parents.put(name, data.parent().getInternalName());
                namespaceOf.put(name, ns);
                familyOf.put(name, family);
                fileOf.put(name, file);
            }
        }
        List<String> names = new ArrayList<>(namespaceOf.keySet());
        java.util.Collections.sort(names);
        ClassLoader loader = Thread.currentThread().getContextClassLoader();
        for (String name : names) {
            // the first class up the chain that is no mod class: the legacy API class the structure is built on
            String up = parents.get(name);
            for (int guard = 0; up != null && namespaceOf.containsKey(up) && guard < 32; guard++) up = parents.get(up);
            if (up == null || !up.startsWith("legacyconnector/")) continue;
            Family family = familyOf.get(name);
            Kind kind = family.kind(up);
            if (kind == null) continue;
            String binary = name.replace('/', '.');
            // a local or anonymous class is a piece of something else; an abstract one is no structure
            if (binary.matches(".*\\$\\d.*")) continue;
            // a world generator is a structure when it builds like one: plants, ores and small trees are world generators too
            if (kind == Kind.GENERATOR && !buildsStructure(fileOf.get(name), name)) continue;
            try {
                Class<?> c = Class.forName(binary, false, loader);
                if (java.lang.reflect.Modifier.isAbstract(c.getModifiers()) || c.isInterface()) continue;
            } catch (ClassNotFoundException | LinkageError | RuntimeException e) {
                continue;
            }
            ResourceLocation id = newId(namespaceOf.get(name), binary, taken);
            if (id == null) continue;
            FOUND.put(binary, id);
            KINDS.put(binary, kind);
            FAMILY_OF.put(binary, family);
        }
    }

    /** Block writes a generator class must make (call sites) to count as a structure without placing chests or spawners. */
    private static final int WRITE_SITES = 12;
    private static final java.util.Set<String> WRITES = java.util.Set.of("setBlock", "setBlockToAir", "setBlockMetadataWithNotify", "func_147449_b",
            "func_147465_d", "func_147468_f", "func_72832_d", "func_72921_c", "func_94575_c");

    /**
     * Whether a world generator class builds a structure: it places tile entities (chests, spawners: it fills or reads them back) or
     * names loot (chest contents), or writes blocks from many places in its code (a hand-built structure; a plant, ore or tree generator
     * loops over a few writes).
     */
    private static boolean buildsStructure(net.minecraftforge.forgespi.locating.IModFile file, String name) {
        byte[] bytes;
        try {
            java.nio.file.Path p = file.findResource(name + ".class");
            if (!java.nio.file.Files.isRegularFile(p)) return false;
            bytes = java.nio.file.Files.readAllBytes(p);
        } catch (Exception e) {
            return false;
        }
        int[] writes = {0};
        boolean[] tiles = {false};
        try {
            new org.objectweb.asm.ClassReader(bytes).accept(new org.objectweb.asm.ClassVisitor(org.objectweb.asm.Opcodes.ASM9) {
                @Override
                public org.objectweb.asm.MethodVisitor visitMethod(int access, String n, String desc, String sig, String[] ex) {
                    return new org.objectweb.asm.MethodVisitor(org.objectweb.asm.Opcodes.ASM9) {
                        @Override
                        public void visitMethodInsn(int op, String owner, String m, String d, boolean itf) {
                            if (WRITES.contains(m)) writes[0]++;
                            if (m.equals("getTileEntity") || m.equals("func_147438_o") || m.equals("setTileEntity") || m.equals("func_147455_a")
                                    || owner.endsWith("/ChestGenHooks") || owner.endsWith("/WeightedRandomChestContent")) tiles[0] = true;
                        }

                        @Override
                        public void visitTypeInsn(int op, String type) {
                            if (type.endsWith("/TileEntityChest") || type.endsWith("/TileEntityMobSpawner")) tiles[0] = true;
                        }
                    };
                }
            }, org.objectweb.asm.ClassReader.SKIP_DEBUG | org.objectweb.asm.ClassReader.SKIP_FRAMES);
        } catch (RuntimeException e) {
            return false;
        }
        return tiles[0] || writes[0] >= WRITE_SITES;
    }

    private static String namespace(String modId) {
        if (modId == null) return "legacyconnector";
        String ns = modId.toLowerCase(java.util.Locale.ROOT).replaceAll("[^a-z0-9_.-]", "_");
        return ns.isEmpty() || ns.equals("minecraft") ? "legacyconnector" : ns;
    }

    /** {@code ComponentWitchHut} -> {@code witch_hut}; {@code WorldGenMound} -> {@code mound}; the mod's own name is dropped too. */
    private static ResourceLocation newId(String ns, String binary, java.util.function.Predicate<ResourceLocation> taken) {
        String simple = binary.substring(binary.lastIndexOf('.') + 1).replace('$', '_');
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < simple.length(); i++) {
            char c = simple.charAt(i);
            if (Character.isUpperCase(c)) {
                char prev = i > 0 ? simple.charAt(i - 1) : '_';
                char next = i + 1 < simple.length() ? simple.charAt(i + 1) : '_';
                if (Character.isLowerCase(prev) || Character.isDigit(prev) || (Character.isUpperCase(prev) && Character.isLowerCase(next))) sb.append('_');
                sb.append(Character.toLowerCase(c));
            } else {
                sb.append(Character.isLetterOrDigit(c) ? c : '_');
            }
        }
        String name = sb.toString().replaceAll("_+", "_").replaceAll("^_|_$", "");
        name = name.replaceAll("^(component|world_gen|worldgen|gen|structure)_", "").replaceAll("_(component|world_gen|worldgen|gen|generator)$", "");
        if (name.startsWith(ns + "_")) name = name.substring(ns.length() + 1);
        if (name.isEmpty()) name = "structure";
        ResourceLocation id = ResourceLocation.tryBuild(ns, "legacy/" + name);
        if (id == null) return null;
        String p = id.getPath();
        for (int n = 2; taken.test(id) || FOUND.containsValue(id); n++) id = id.withPath(p + "_" + n);
        return id;
    }

    /** Builds a structure class where {@code /place structure} stands (from {@link LegacyPlacedPiece}). */
    static void place(WorldGenLevel level, String className, BlockPos pos, long seed) {
        Family family = FAMILY_OF.get(className);
        Kind kind = KINDS.get(className);
        if (family == null || kind == null) return;
        Supplier<String> what = () -> className + " at " + pos.toShortString();
        try {
            Class<?> c = Class.forName(className, true, Thread.currentThread().getContextClassLoader());
            boolean[] built = {false};
            // under the mod's lock: its generators may be running on generation workers meanwhile
            dev.modding.legacyconnector.core.LegacyModLocks.serverSide(dev.modding.legacyconnector.core.LegacyModLocks.of(c),
                    () -> built[0] = family.place(level, c, kind, pos, seed));
            if (!built[0]) LOG.info("/place: legacy structure {} built nothing (it may refuse the ground there, as in its own generation)", what.get());
        } catch (ClassNotFoundException | RuntimeException | LinkageError e) {
            LOG.warn("/place: legacy structure {} failed: {}", what.get(), e.toString());
        }
    }

    /** Whether a class is a structure class (has an id). */
    public static boolean known(String className) {
        return BY_CLASS.containsKey(className);
    }
}
