package dev.modding.legacyconnector.compat.jdk;

import static org.junit.jupiter.api.Assertions.assertNotNull;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.jar.JarOutputStream;
import java.util.zip.ZipEntry;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ModJarFilesTest {
    @TempDir
    Path tempDir;

    // Applied Energistics 2 opens its own jar by URL.getPath(), "/C:/..." on Windows, which java.io.File accepts and Path.of does not
    @Test
    void opensAJarNamedByAUrlPath() throws Exception {
        Path jar = tempDir.resolve("mod.jar");
        try (JarOutputStream out = new JarOutputStream(Files.newOutputStream(jar))) {
            out.putNextEntry(new ZipEntry("recipes/index.recipe"));
        }

        try (var opened = ModJarFiles.jarFile(jar.toUri().toURL().getPath())) {
            assertNotNull(opened.getEntry("recipes/index.recipe"));
        }
    }
}
