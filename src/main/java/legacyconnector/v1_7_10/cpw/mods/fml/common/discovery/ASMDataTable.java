package legacyconnector.v1_7_10.cpw.mods.fml.common.discovery;

import java.io.File;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import net.minecraftforge.fml.ModList;

/**
 * FML's annotation index over all mods, built from Forge's scan data. Legacy annotation names are accepted both
 * as written by the mod ("cpw.mods.fml.common.Mod$Instance") and as relocated into the shim.
 */
public class ASMDataTable {
    private static ASMDataTable instance;
    private final Map<String, Set<ASMData>> byAnnotation = new HashMap<>();
    /** The annotations by the mod file they were found in, built on the first {@link #getAnnotationsFor} after a change (asked once per mod). */
    private Map<File, com.google.common.collect.SetMultimap<String, ASMData>> byFile;

    private synchronized void mcc$add(String annotation, ASMData data) {
        byAnnotation.computeIfAbsent(annotation, k -> new LinkedHashSet<>()).add(data);
        byFile = null;
    }
    private final Map<String, Set<ModCandidate>> byPackage = new HashMap<>();

    public static synchronized ASMDataTable mcc$get() {
        if (instance == null) instance = new ASMDataTable(true);
        return instance;
    }

    public ASMDataTable() {
    }

    private ASMDataTable(boolean scan) {
        Map<File, File> originals = new HashMap<>();
        for (var mod : dev.modding.legacyconnector.core.LegacyMods.ordered()) {
            originals.put(mod.sourceFile().toFile(), mod.originalFile().toFile());
        }
        for (var scanData : ModList.get().getAllScanData()) {
            File file = null;
            try {
                if (!scanData.getIModInfoData().isEmpty()) file = scanData.getIModInfoData().get(0).getFile().getFilePath().toFile();
            } catch (RuntimeException ignored) {
                // file system without java.io.File paths
            }
            ModCandidate candidate = new ModCandidate(originals.getOrDefault(file, file));
            for (var c : scanData.getClasses()) {
                if (discovered(c.clazz().getInternalName())) candidate.mcc$addClass(c.clazz().getInternalName());
            }
            for (String pkg : candidate.getContainedPackages()) byPackage.computeIfAbsent(pkg, k -> new LinkedHashSet<>()).add(candidate);
            for (var a : scanData.getAnnotations()) {
                if (!discovered(a.clazz().getInternalName())) continue;
                String annotation = a.annotationType().getClassName();
                String className = a.clazz().getClassName();
                ASMData data = new ASMData(candidate, annotation, className, a.memberName(), convert(a.annotationData()));
                mcc$add(annotation, data);
            }
        }
    }

    /**
     * FML 1.7.10's class file pattern ({@code ModDiscoverer.classFile}): a Scala object's module class {@code Foo$.class} never matched it, so
     * FML's table had no annotations of module classes, only of their companion's static forwarders. Mods relied on that: LambdaLib calls
     * each {@code @RegPreInitCallback} method it finds with a null receiver, which only the static forwarder takes (AcademyCraft failed preInit).
     */
    private static final java.util.regex.Pattern CLASS_FILE = java.util.regex.Pattern.compile("[^\\s\\$]+(\\$[^\\s]+)?\\.class$");

    static boolean discovered(String internalName) {
        return internalName == null || CLASS_FILE.matcher(internalName + ".class").matches();
    }

    /** Forge's scan data holds its own enum holders; legacy code casts them to FML's (or to an accessor mixin of FML's). */
    private static Map<String, Object> convert(Map<String, Object> data) {
        return dev.modding.legacyconnector.core.util.ModScanAnnotations.convert(data, legacyconnector.v1_7_10.cpw.mods.fml.common.discovery.asm.ModAnnotation.EnumHolder::new);
    }

    public Set<ASMData> getAll(String annotation) {
        Set<ASMData> out = new LinkedHashSet<>(byAnnotation.getOrDefault(annotation, Set.of()));
        if (!annotation.startsWith("legacyconnector.")) out.addAll(byAnnotation.getOrDefault("legacyconnector.v1_7_10." + annotation, Set.of()));
        else out.addAll(byAnnotation.getOrDefault(annotation.substring("legacyconnector.v1_7_10.".length()), Set.of()));
        return out;
    }

    public com.google.common.collect.SetMultimap<String, ASMData> getAnnotationsFor(legacyconnector.v1_7_10.cpw.mods.fml.common.ModContainer container) {
        File source = container == null ? null : container.getSource();
        // the candidates are the translated jars (cache), the container's source is the jar the user installed
        File translated = container instanceof dev.modding.legacyconnector.v1_7_10.LegacyModContainer1710 c ? c.record().sourceFile().toFile() : null;
        return mcc$annotationsOf(source, translated);
    }

    /** The annotations found in {@code source} and in {@code translated}, the file the scan read when it is another one (either may be null). */
    com.google.common.collect.SetMultimap<String, ASMData> mcc$annotationsOf(File source, File translated) {
        com.google.common.collect.SetMultimap<String, ASMData> out = com.google.common.collect.LinkedHashMultimap.create();
        if (source == null) return out;
        Map<File, com.google.common.collect.SetMultimap<String, ASMData>> index;
        synchronized (this) {
            if (byFile == null) {
                index = new HashMap<>();
                for (var e : byAnnotation.entrySet()) {
                    for (ASMData d : e.getValue()) {
                        File file = d.getCandidate() == null ? null : d.getCandidate().getModContainer();
                        if (file != null) index.computeIfAbsent(file, k -> com.google.common.collect.LinkedHashMultimap.create()).put(e.getKey(), d);
                    }
                }
                byFile = index;
            }
            index = byFile;
        }
        var own = index.get(source);
        if (own != null) out.putAll(own);
        var scanned = translated == null || translated.equals(source) ? null : index.get(translated);
        if (scanned != null) out.putAll(scanned);
        return out;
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
