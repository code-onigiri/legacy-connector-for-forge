package legacyconnector.v1_12_2.net.minecraftforge.fml.common.discovery;

import dev.modding.legacyconnector.core.flags.Flags;
import java.io.File;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import net.minecraftforge.fml.ModList;

/**
 * FML's annotation index over all mods, built from NeoForge's scan data. Legacy annotation names are accepted both
 * as written by the mod ("cpw.mods.fml.common.Mod$Instance") and as relocated into the shim.
 */
public class ASMDataTable {
    private static ASMDataTable instance;
    private final Map<String, Set<ASMData>> byAnnotation = new HashMap<>();
    /**
     * The annotations by the mod file they were found in, built on the first {@link #getAnnotationsFor} after a change. Mods' annotation
     * handlers (config injection, network wrappers, event subscribers) ask it once per mod; each ask walked every annotation of the pack
     * comparing files (on Windows a case-insensitive string compare): half of all 1.12.2 mod loading time in a 200-mod pack.
     */
    private Map<File, com.google.common.collect.SetMultimap<String, ASMData>> byFile;

    private synchronized void mcc$add(String annotation, ASMData data) {
        byAnnotation.computeIfAbsent(annotation, k -> new LinkedHashSet<>()).add(data);
        byFile = null;
    }

    private synchronized Map<File, com.google.common.collect.SetMultimap<String, ASMData>> byFile() {
        if (byFile == null) {
            Map<File, com.google.common.collect.SetMultimap<String, ASMData>> index = new HashMap<>();
            for (var e : byAnnotation.entrySet()) {
                for (ASMData d : e.getValue()) {
                    File file = d.getCandidate() == null ? null : d.getCandidate().getModContainer();
                    if (file != null) index.computeIfAbsent(file, k -> com.google.common.collect.LinkedHashMultimap.create()).put(e.getKey(), d);
                }
            }
            byFile = index;
        }
        return byFile;
    }
    private final Map<String, Set<ModCandidate>> byPackage = new HashMap<>();

    public static synchronized ASMDataTable mcc$get() {
        if (instance == null) instance = new ASMDataTable(true);
        return instance;
    }

    public ASMDataTable() {
    }

    private ASMDataTable(boolean scan) {
        java.util.Set<String> seen = new java.util.HashSet<>();
        for (var scanData : ModList.get().getAllScanData()) {
            File file = null;
            try {
                if (!scanData.getIModInfoData().isEmpty()) file = scanData.getIModInfoData().get(0).getFile().getFilePath().toFile();
            } catch (RuntimeException ignored) {
                // file system without java.io.File paths
            }
            ModCandidate candidate = new ModCandidate(file);
            for (var c : scanData.getClasses()) candidate.mcc$addClass(c.clazz().getInternalName());
            for (String pkg : candidate.getContainedPackages()) byPackage.computeIfAbsent(pkg, k -> new LinkedHashSet<>()).add(candidate);
            // NeoForge's scan lists the annotations nested in a repeatable container ({@code @A({@code @B(1)}, {@code @B(2)})}) as entries of their own; FML's did not
            java.util.Set<String> nested = new java.util.HashSet<>();
            for (var a : scanData.getAnnotations()) {
                if (a.annotationData().get("value") instanceof java.util.List<?> list) {
                    for (Object element : list) {
                        if (element instanceof Map<?, ?>) nested.add(a.clazz().getClassName() + "|" + a.memberName() + "|" + element);
                    }
                }
            }
            for (var a : scanData.getAnnotations()) {
                if (nested.contains(a.clazz().getClassName() + "|" + a.memberName() + "|" + a.annotationData())) continue;
                String annotation = a.annotationType().getClassName();
                String className = a.clazz().getClassName();
                if (Flags.DEBUG_ASM.get() != null && className.contains(Flags.DEBUG_ASM.get())) {
                    org.slf4j.LoggerFactory.getLogger("LegacyConnector/Asm").info("{} on {} member {}: {}", annotation, className, a.memberName(), a.annotationData());
                }
                // the same class can be in two scan results (a translated jar and its split companion): one entry per class and member
                if (!seen.add(annotation + "|" + className + "|" + a.memberName())) continue;
                ASMData data = new ASMData(candidate, annotation, className, a.memberName(), convert(a.annotationData()));
                mcc$add(annotation, data);
            }
        }
        scanLibraryJars(seen);
    }

    /**
     * FML scanned every jar of the mods folder, also those without a mod of their own: an addon jar (Animania's farm/extra/pets) is only
     * found through the base mod's {@code ASMDataTable.getAll(annotation)}. The game's scan data holds the mods only, so the translated
     * 1.12.2 jars that were made game libraries (no {@code @Mod}) are read here.
     */
    private void scanLibraryJars(java.util.Set<String> seen) {
        ModuleLayer own = ASMDataTable.class.getModule().getLayer();
        if (own == null) return;
        java.util.Set<ModuleLayer> layers = new java.util.LinkedHashSet<>();
        java.util.ArrayDeque<ModuleLayer> todo = new java.util.ArrayDeque<>(java.util.List.of(own));
        while (!todo.isEmpty()) {
            ModuleLayer l = todo.poll();
            if (l != ModuleLayer.boot() && layers.add(l)) todo.addAll(l.parents());
        }
        for (ModuleLayer layer : layers) for (Module module : layer.modules()) {
            java.util.Optional<java.net.URI> location = module.getDescriptor() == null ? java.util.Optional.empty() : layer.configuration().findModule(module.getName()).flatMap(r -> r.reference().location());
            if (location.isEmpty()) continue;
            File file;
            try {
                // a module's location is "file:/x.jar" or the union file system's "union:/x.jar%23151!/"
                java.net.URI uri = location.get();
                String path = "file".equals(uri.getScheme()) ? uri.getPath() : java.net.URLDecoder.decode(uri.getRawPath().replaceAll("%23\\d+!.*$", ""), java.nio.charset.StandardCharsets.UTF_8);
                file = new File(path);
            } catch (RuntimeException e) {
                continue;
            }
            if (!file.isFile()) continue;
            try (java.util.jar.JarFile jar = new java.util.jar.JarFile(file)) {
                java.util.jar.Manifest manifest = jar.getManifest();
                if (manifest == null || !"GAMELIBRARY".equals(manifest.getMainAttributes().getValue("FMLModType"))) continue;
                // Split-package resolution moves classes from translated mods into this generated
                // library, which does not have a single legacy-version manifest attribute. Its
                // annotations still belong in FML's global scan, just like the originals did.
                boolean shared = "legacyconnector.shared.apis".equals(module.getName())
                        && "legacyconnector.shared.apis".equals(manifest.getMainAttributes().getValue("Automatic-Module-Name"));
                if (!shared && !"1.12.2".equals(manifest.getMainAttributes().getValue("LegacyConnector-Legacy-Version"))) continue;
                ModCandidate candidate = new ModCandidate(file);
                var entries = jar.entries();
                while (entries.hasMoreElements()) {
                    var entry = entries.nextElement();
                    String n = entry.getName();
                    if (!n.endsWith(".class") || n.startsWith("META-INF/")) continue;
                    candidate.mcc$addClass(n.substring(0, n.length() - ".class".length()));
                    try (java.io.InputStream in = jar.getInputStream(entry)) {
                        var parser = new legacyconnector.v1_12_2.net.minecraftforge.fml.common.discovery.asm.ASMModParser(in);
                        var scratch = new ASMDataTable();
                        parser.sendToTable(scratch, candidate);
                        for (var set : scratch.byAnnotation.values()) {
                            for (ASMData d : set) {
                                if (!seen.add(d.getAnnotationName() + "|" + d.getClassName() + "|" + d.getObjectName())) continue;
                                mcc$add(d.getAnnotationName(), d);
                            }
                        }
                    } catch (java.io.IOException | RuntimeException e) {
                        // an unreadable class: skip it
                    }
                }
                for (String pkg : candidate.getContainedPackages()) byPackage.computeIfAbsent(pkg, k -> new LinkedHashSet<>()).add(candidate);
            } catch (java.io.IOException | RuntimeException e) {
                // not a readable jar: skip it
            }
        }
    }

    /** NeoForge's scan data holds its own enum holders; legacy code casts them to FML's. */
    private static Map<String, Object> convert(Map<String, Object> data) {
        Map<String, Object> out = new HashMap<>();
        for (var e : data.entrySet()) out.put(e.getKey(), convertValue(e.getValue()));
        return out;
    }

    private static Object convertValue(Object v) {
        if (v != null && v.getClass().getName().endsWith("$EnumHolder")) {
            try {
                String desc = (String) v.getClass().getMethod("getDesc").invoke(v);
                String val = (String) v.getClass().getMethod("getValue").invoke(v);
                return new legacyconnector.v1_12_2.net.minecraftforge.fml.common.discovery.asm.ModAnnotation.EnumHolder(desc, val);
            } catch (ReflectiveOperationException ignored) {
                try {
                    String desc = (String) v.getClass().getMethod("desc").invoke(v);
                    String val = (String) v.getClass().getMethod("value").invoke(v);
                    return new legacyconnector.v1_12_2.net.minecraftforge.fml.common.discovery.asm.ModAnnotation.EnumHolder(desc, val);
                } catch (ReflectiveOperationException ignored2) {
                }
            }
        }
        if (v instanceof java.util.List<?> list) {
            java.util.List<Object> out = new java.util.ArrayList<>();
            for (Object o : list) out.add(convertValue(o));
            return out;
        }
        return v;
    }

    /** Forge passes the candidate jar's @Mod annotation records to infer an annotation's owner. */
    public static String getOwnerModID(Set<ASMData> mods, ASMData target) {
        if (mods.size() == 1) return (String) mods.iterator().next().getAnnotationInfo().get("modid");
        for (ASMData mod : mods) {
            if (target.getClassName().startsWith(mod.getClassName())) {
                return (String) mod.getAnnotationInfo().get("modid");
            }
        }
        return null;
    }

    public Set<ASMData> getAll(String annotation) {
        Set<ASMData> out = new LinkedHashSet<>(byAnnotation.getOrDefault(annotation, Set.of()));
        if (!annotation.startsWith("legacyconnector.")) out.addAll(byAnnotation.getOrDefault("legacyconnector.v1_12_2." + annotation, Set.of()));
        else out.addAll(byAnnotation.getOrDefault(annotation.substring("legacyconnector.v1_12_2.".length()), Set.of()));
        return out;
    }

    public com.google.common.collect.SetMultimap<String, ASMData> getAnnotationsFor(legacyconnector.v1_12_2.net.minecraftforge.fml.common.ModContainer container) {
        com.google.common.collect.SetMultimap<String, ASMData> out = com.google.common.collect.LinkedHashMultimap.create();
        File source = container == null ? null : container.getSource();
        if (source == null) return out;
        // the candidates are the translated jars (cache), the container's source is the jar the user installed
        File translated = container instanceof dev.modding.legacyconnector.v1_12_2.LegacyModContainer1122 c ? c.record().sourceFile().toFile() : null;
        var index = byFile();
        var own = index.get(source);
        if (own != null) out.putAll(own);
        if (translated != null && !translated.equals(source)) {
            var fromTranslated = index.get(translated);
            if (fromTranslated != null) out.putAll(fromTranslated);
        }
        return out;
    }

    /** Opt-in diagnosis of indexed annotations and public static field values after a mod's preInit. */
    public void mcc$debugFields(dev.modding.legacyconnector.v1_12_2.LegacyModContainer1122 container) {
        String filter = Flags.DEBUG_ASM.get();
        Class<?> owner = container.record().mainClass;
        if (filter == null || owner == null || !owner.getName().contains(filter)) return;
        var log = org.slf4j.LoggerFactory.getLogger("LegacyConnector/Asm");
        var local = getAnnotationsFor(container);
        log.info("Annotation ownership for {}: loader={}, source={}, translated={}, local annotations={}",
                owner.getName(), owner.getClassLoader(), container.getSource(), container.record().sourceFile(), local.size());
        for (var entry : byAnnotation.entrySet()) for (ASMData data : entry.getValue()) {
            if (!owner.getName().equals(data.getClassName())) continue;
            File candidate = data.getCandidate() == null ? null : data.getCandidate().getModContainer();
            try {
                var field = owner.getField(data.getObjectName());
                if (!java.lang.reflect.Modifier.isStatic(field.getModifiers())) continue;
                Object value = field.get(null);
                log.info("Annotation {} on {}.{} candidate={} local={} valueType={} valueLoader={}",
                        entry.getKey(), owner.getName(), field.getName(), candidate,
                        local.containsEntry(entry.getKey(), data), value == null ? null : value.getClass().getName(),
                        value == null ? null : value.getClass().getClassLoader());
            } catch (NoSuchFieldException ignored) {
                // Annotation belongs to a method, class, or non-public field.
            } catch (ReflectiveOperationException | LinkageError | RuntimeException e) {
                log.info("Cannot inspect annotation {} on {}.{}: {}", entry.getKey(), owner.getName(), data.getObjectName(), e.toString());
            }
        }
    }

    public Set<ModCandidate> getCandidatesFor(String pkg) {
        return new LinkedHashSet<>(byPackage.getOrDefault(pkg, Set.of()));
    }

    public void addASMData(ModCandidate candidate, String annotation, String className, String objectName, Map<String, Object> info) {
        mcc$add(annotation, new ASMData(candidate, annotation, className, objectName, info));
    }

    public static final class ASMData implements Cloneable {
        private final ModCandidate candidate;
        private final String annotationName;
        private final String className;
        private final String objectName;
        private final Map<String, Object> annotationInfo;

        public ASMData(ModCandidate candidate, String annotationName, String className, String objectName, Map<String, Object> info) {
            this.candidate = candidate;
            this.annotationName = annotationName;
            this.className = className;
            this.objectName = objectName;
            this.annotationInfo = info;
        }

        public ModCandidate getCandidate() {
            return candidate;
        }

        public String getAnnotationName() {
            return annotationName;
        }

        public String getClassName() {
            return className;
        }

        public String getObjectName() {
            return objectName;
        }

        public Map<String, Object> getAnnotationInfo() {
            return annotationInfo;
        }

        public ASMData copy(Map<String, Object> newInfo) {
            return new ASMData(candidate, annotationName, className, objectName, newInfo);
        }
    }
}
