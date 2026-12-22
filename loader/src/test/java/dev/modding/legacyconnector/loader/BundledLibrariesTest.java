package dev.modding.legacyconnector.loader;

import static org.junit.jupiter.api.Assertions.*;

import dev.modding.legacyconnector.loader.transform.Hierarchy;
import dev.modding.legacyconnector.loader.shim.ShimIndex;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.jar.JarOutputStream;
import java.util.zip.ZipEntry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class BundledLibrariesTest {

    @TempDir
    Path tempDir;

    // GTNHextLib nests both builds
    @Test
    void picksTheJava17BuildOfANestedJvmDowngraderRuntime() throws IOException {
        String dir = "META-INF/falsepatternlib_repo/xyz/wagyourtail/jvmdowngrader/jvmdowngrader-java-api/2.0.1/";
        Path jar = tempDir.resolve("gtnhextlib-like.jar");
        try (JarOutputStream zip = new JarOutputStream(Files.newOutputStream(jar))) {
            for (String v : new String[] {"8", "17"}) {
                zip.putNextEntry(new ZipEntry(dir + "jvmdowngrader-java-api-2.0.1-downgraded-" + v + ".jar"));
                zip.closeEntry();
            }
        }

        try (var zip = new java.util.zip.ZipFile(jar.toFile())) {
            assertEquals(dir + "jvmdowngrader-java-api-2.0.1-downgraded-17.jar", BundledLibraries.jvmDowngraderRuntime(zip));
        }
    }

    // a class taken for absent is translated into a throw of NoClassDefFoundError, although its jar is loaded
    @Test
    void classesOfANestedLibraryAreNotAbsent() {
        String record = "xyz/wagyourtail/jvmdg/j16/stub/java_base/J_L_Record";
        var hierarchy = new Hierarchy(ShimIndex.empty(), getClass().getClassLoader());
        assertTrue(hierarchy.isAbsent(record));

        Hierarchy.nestedLibraryClasses(Set.of(record));
        try {
            assertFalse(hierarchy.isAbsent(record));
        } finally {
            Hierarchy.nestedLibraryClasses(Set.of());
        }
    }

    private static byte[] jarOf(String... names) throws IOException {
        var bytes = new java.io.ByteArrayOutputStream();
        try (JarOutputStream zip = new JarOutputStream(bytes)) {
            for (String name : names) {
                zip.putNextEntry(new ZipEntry(name));
                zip.closeEntry();
            }
        }
        return bytes.toByteArray();
    }

    @Test
    void jaxbIsWrittenAsAnAutomaticModule() throws IOException {
        Path jar = tempDir.resolve("jaxb-impl-2.3.9.jar");
        BundledLibraries.writeLibrary(jarOf("module-info.class", "META-INF/versions/9/module-info.class", "com/sun/xml/bind/A.class"), jar, Set.of(), true);
        try (var zip = new java.util.zip.ZipFile(jar.toFile())) {
            assertTrue(zip.stream().noneMatch(e -> e.getName().endsWith("module-info.class")));
            assertNotNull(zip.getEntry("com/sun/xml/bind/A.class"));
        }
    }

    // DatatypeConverter alone (Applied Energistics 2) is replaced by LegacyRemapper
    @Test
    void onlyRealJaxbUseLoadsJaxb() throws IOException {
        for (String used : new String[] {"javax/xml/bind/JAXBContext", "javax/xml/bind/DatatypeConverter"}) {
            Path jar = tempDir.resolve(used.substring(used.lastIndexOf('/') + 1) + ".jar");
            try (JarOutputStream zip = new JarOutputStream(Files.newOutputStream(jar))) {
                zip.putNextEntry(new ZipEntry("mod/Config.class"));
                zip.write(used.getBytes(java.nio.charset.StandardCharsets.US_ASCII));
                zip.closeEntry();
            }
            assertEquals(used.endsWith("JAXBContext"), BundledLibraries.scanUsage(jar).contains("jaxb"), used);
        }
    }

    // UniMixins (GTNH) shades MixinExtras; the translation drops that copy, so Legacy Connector must still load its own
    @Test
    void shadedMixinExtrasDoesNotCountAsCarried() throws IOException {
        Path jar = tempDir.resolve("unimixins-like.jar");
        try (OutputStream out = Files.newOutputStream(jar); JarOutputStream zip = new JarOutputStream(out)) {
            for (String name : new String[] {
                    "com/llamalad7/mixinextras/injector/wrapoperation/Operation.class",
                    "gnu/trove/map/TIntObjectMap.class"}) {
                zip.putNextEntry(new ZipEntry(name));
                zip.write(new byte[] {(byte) 0xCA, (byte) 0xFE, (byte) 0xBA, (byte) 0xBE});
                zip.closeEntry();
            }
        }

        Set<String> usage = BundledLibraries.scanUsage(jar);

        assertFalse(usage.stream().anyMatch(u -> u.startsWith(BundledLibraries.OWN + "mixinextras:")), usage.toString());
        assertTrue(usage.contains(BundledLibraries.OWN + "trove:gnu/trove/map"), usage.toString());
    }

    // OpenComputers has one class of its own in com/typesafe/config/impl
    @Test
    void aLibraryPackageAModAddsToKeepsTheLibrarysClasses() throws IOException {
        String pkg = "com/typesafe/config/impl";
        byte[] library = jarOf("com/typesafe/config/Config.class", pkg + "/Parseable.class", pkg + "/Path.class");
        Path adds = Files.write(tempDir.resolve("adds.jar"), jarOf("li/cil/oc/Settings.class", pkg + "/Hook.class"));
        Path copy = Files.write(tempDir.resolve("copy.jar"), jarOf(pkg + "/Parseable.class", pkg + "/Hook.class"));
        assertTrue(BundledLibraries.onlyAdds(library, adds, pkg));
        assertFalse(BundledLibraries.onlyAdds(library, copy, pkg));

        Path rest = tempDir.resolve("rest.jar");
        BundledLibraries.writePackages(library, rest, Set.of(pkg));
        var merged = SplitPackageResolver.resolve(java.util.List.of(adds, rest), tempDir);
        java.util.Map<String, Integer> found = new java.util.TreeMap<>();
        java.util.List<Path> all = new java.util.ArrayList<>(merged.jars());
        if (merged.sharedLibrary() != null) all.add(merged.sharedLibrary());
        for (Path jar : all) {
            try (var zip = new java.util.zip.ZipFile(jar.toFile())) {
                zip.stream().map(ZipEntry::getName).filter(n -> n.startsWith(pkg) && n.endsWith(".class")).forEach(n -> found.merge(n, 1, Integer::sum));
            }
        }
        assertEquals(java.util.Map.of(pkg + "/Hook.class", 1, pkg + "/Parseable.class", 1, pkg + "/Path.class", 1), found);
    }
}
