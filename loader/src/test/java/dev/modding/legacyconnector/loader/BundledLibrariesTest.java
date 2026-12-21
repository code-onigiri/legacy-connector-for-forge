package dev.modding.legacyconnector.loader;

import static org.junit.jupiter.api.Assertions.*;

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
}
