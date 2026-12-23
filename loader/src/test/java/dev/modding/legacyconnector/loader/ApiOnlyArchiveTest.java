package dev.modding.legacyconnector.loader;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ApiOnlyArchiveTest {
    @TempDir
    Path dir;

    private Path zip(String name, Map<String, String> entries) throws IOException {
        Path file = dir.resolve(name);
        try (OutputStream out = Files.newOutputStream(file); ZipOutputStream z = new ZipOutputStream(out)) {
            for (var e : entries.entrySet()) {
                z.putNextEntry(new ZipEntry(e.getKey()));
                z.write(e.getValue().getBytes(StandardCharsets.UTF_8));
                z.closeEntry();
            }
        }
        return file;
    }

    @Test
    void apiSourcesAndClassesHoldNoMod() throws IOException {
        assertTrue(ApiOnlyArchive.test(zip("a.zip", Map.of("com/x/api/Thing.java", "interface Thing {}", "com/x/api/sub/Other.class", ""))));
    }

    @Test
    void anythingThatCouldBeAModIsNotApiOnly() throws IOException {
        assertFalse(ApiOnlyArchive.test(zip("mod.jar", Map.of("com/x/api/Mod.class", "Lcpw/mods/fml/common/Mod;"))));
        assertFalse(ApiOnlyArchive.test(zip("info.jar", Map.of("com/x/api/A.class", "", "mcmod.info", "[{\"modid\": \"x\"}]"))));
        assertFalse(ApiOnlyArchive.test(zip("plain.jar", Map.of("com/x/api/A.class", "", "com/x/Thing.class", ""))));
        assertFalse(ApiOnlyArchive.test(zip("modloader.jar", Map.of("api/mod_X.class", ""))));
        assertFalse(ApiOnlyArchive.test(zip("resources.jar", Map.of("assets/a.png", ""))));
    }
}
