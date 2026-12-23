package dev.modding.legacyconnector.loader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import dev.modding.legacyconnector.loader.shim.ShimIndex;
import dev.modding.legacyconnector.loader.transform.LegacyJarTransformer;
import dev.modding.legacyconnector.loader.transform.MixinToggleConfigs;
import org.objectweb.asm.ClassWriter;
import org.objectweb.asm.Opcodes;

/**
 * A launch with an empty cache in which a coremod plugin writes its config while the jars are translated on two threads (#717): the config is
 * part of the translation's file name, so the translated jar was looked for under another name than it was written to and the discovery of
 * every legacy mod ended in SplitPackageResolver.
 */
class ColdCacheConfigTest implements Opcodes {
    private static final Map<LegacyVersion, byte[]> MOD_SET = Map.of(LegacyVersion.V1_12_2, new byte[] {1});

    @TempDir Path dir;

    @AfterEach
    void reset() {
        MixinToggleConfigs.configure(null);
    }

    private static byte[] type(String name, boolean toggles) {
        ClassWriter w = new ClassWriter(0);
        w.visit(V1_8, ACC_PUBLIC, name, null, "java/lang/Object", null);
        if (toggles) {
            var config = w.visitAnnotation("Lfermiumbooter/annotations/MixinConfig;", true);
            config.visit("name", "booter");
            config.visitEnd();
            var field = w.visitField(ACC_PUBLIC | ACC_STATIC, "patch", "Z", null, null);
            var toggle = field.visitAnnotation("Lfermiumbooter/annotations/MixinConfig$MixinToggle;", true);
            toggle.visit("earlyMixin", "mixins.booter.json");
            toggle.visit("defaultValue", true);
            toggle.visitEnd();
            field.visitEnd();
        }
        w.visitEnd();
        return w.toByteArray();
    }

    private LegacyJar jar(String file, Map<String, byte[]> entries) throws Exception {
        Path path = dir.resolve(file);
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(path))) {
            for (var e : entries.entrySet()) {
                out.putNextEntry(new JarEntry(e.getKey()));
                out.write(e.getValue());
                out.closeEntry();
            }
        }
        LegacyJar jar = new LegacyJar(path);
        jar.version = LegacyVersion.V1_12_2;
        return jar;
    }

    @Test
    void aConfigWrittenDuringTranslationKeepsTheNames() throws Exception {
        LegacyJar booter = jar("booter.jar", Map.of("mixins.booter.json", "{\"package\":\"booter.mixin\"}".getBytes(StandardCharsets.UTF_8),
                "booter/Config.class", type("booter/Config", true), "shaded/lib/Util.class", type("shaded/lib/Util", false)));
        LegacyJar mod = jar("mod.jar", Map.of("mod/Main.class", type("mod/Main", false), "shaded/lib/Util.class", type("shaded/lib/Util", false)));
        List<LegacyJar> jars = List.of(booter, mod);
        Path cache = Files.createDirectories(dir.resolve("cache"));
        Path config = Files.createDirectories(dir.resolve("config")).resolve("booter.cfg");

        // launch 1: no cache, no config; the "plugin" writes a file that differs from the defaults as the classes are read
        MixinToggleConfigs.configure(dir);
        LegacyJarTransformer transformer = new LegacyJarTransformer(new ShimIndex(new HashMap<>()), getClass().getClassLoader())
                .patcher((jar, name, bytes) -> {
                    try {
                        Files.writeString(config, "general {\n    B:patch=false\n}\n", StandardCharsets.UTF_8);
                    } catch (java.io.IOException e) {
                        throw new java.io.UncheckedIOException(e);
                    }
                    return bytes;
                });
        Map<LegacyJar, Path> outputs = new IdentityHashMap<>();
        List<Path> translated = new ArrayList<>();
        try (TranslationPool pool = new TranslationPool(transformer, 2)) {
            for (LegacyJar jar : jars) pool.submit(jar, LegacyModLocator.outputOf(outputs, cache, jar, MOD_SET), Map.of());
            for (LegacyJar jar : jars) {
                pool.take(jar, LegacyModLocator.outputOf(outputs, cache, jar, MOD_SET), Map.of());
                // named anew, as the steps after the translation do (shared cache key, carry-over to a new runtime key)
                translated.add(LegacyModLocator.outputOf(new IdentityHashMap<>(), cache, jar, MOD_SET));
            }
        }
        assertTrue(Files.exists(config), "the config was written during the translation");
        for (Path p : translated) assertTrue(Files.isRegularFile(p), "translated under the name it is looked for: " + p);
        SplitPackageResolver.Outcome split = SplitPackageResolver.resolve(translated, cache, Set.of());
        assertEquals(Set.of("shaded/lib"), split.sharedPackages());
        for (Path p : split.jars()) assertTrue(Files.isRegularFile(p), p.toString());

        // launch 2 with the defaults in the file: the same names, so nothing is translated again
        Files.writeString(config, "general {\n    B:patch=true\n    B:other=true\n}\n", StandardCharsets.UTF_8);
        MixinToggleConfigs.configure(dir);
        assertEquals(translated, names(cache, jars));

        // the player turns the toggle off: only the jar that has it is translated again
        Files.writeString(config, "general {\n    B:patch=false\n    B:other=true\n}\n", StandardCharsets.UTF_8);
        MixinToggleConfigs.configure(dir);
        List<Path> changed = names(cache, jars);
        assertNotEquals(translated.get(0), changed.get(0));
        assertEquals(translated.get(1), changed.get(1));
    }

    private static List<Path> names(Path cache, List<LegacyJar> jars) throws Exception {
        List<Path> out = new ArrayList<>();
        for (LegacyJar jar : jars) out.add(LegacyModLocator.outputOf(new IdentityHashMap<>(), cache, jar, MOD_SET));
        return out;
    }
}
