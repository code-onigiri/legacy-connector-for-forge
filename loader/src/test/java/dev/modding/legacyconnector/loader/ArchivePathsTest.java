package dev.modding.legacyconnector.loader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ArchivePathsTest {
    @Test
    void namesOfRealArchivesStayUsable() {
        for (String n : new String[] {"EnderCore-1.12.2-0.5.78-core.jar", "OTG-Core.jar", "[1.4.7] Some Mod v1.2 (Client).zip", "Mod's+Pack,1.jar", "Common.jar", "..x.jar"}) {
            assertEquals(n, ArchivePaths.plainArchiveName(n));
        }
        assertEquals("ImmersiveEngineering-0.12-98-core.jar", ArchivePaths.plainArchiveName("META-INF/libraries/ImmersiveEngineering-0.12-98-core.jar"));
        assertEquals("mod_One.zip", ArchivePaths.plainArchiveName("Pack\\mods\\mod_One.zip"));
        assertEquals("x.jar", ArchivePaths.plainArchiveName("/x.jar"));
        assertEquals("x.jar", ArchivePaths.plainArchiveName("./x.jar"));
    }

    @Test
    void namesThatAreNoPlainFileAreRefused() {
        for (String n : new String[] {null, "", " ", "libs/", ".", "..", "../x.jar", "..\\x.jar", "a/../../x.jar", "a/.. /x.jar", "C:\\x.jar", "C:x.jar", "x.jar:y.jar",
                "x\n.jar", "x\0.jar", "x.jar.", "x.jar ", "NUL.jar", "com1.jar", "lib/aux.zip", ".jar"}) {
            assertNull(ArchivePaths.plainArchiveName(n), () -> "\"" + n + "\"");
        }
        assertNull(ArchivePaths.plainArchiveName("run.exe"));
        assertEquals("run.exe", ArchivePaths.plainName("run.exe"));
    }

    @Test
    void targetsStayBelowTheirFolder(@TempDir Path dir) {
        assertEquals(dir.resolve("x.jar"), ArchivePaths.child(dir, "x.jar"));
        for (String n : new String[] {null, "", ".", "..", "../x", "a/x", "a\\x", "/x", "C:\\x"}) assertNull(ArchivePaths.child(dir, n), () -> "\"" + n + "\"");
        assertEquals(dir.resolve("village/house.nbt"), ArchivePaths.inside(dir, "village/house.nbt"));
        for (String n : new String[] {null, "", ".", "../x", "a/../../x", "a\\..\\..\\x", "/x", "\\x", "\\\\host\\x", "C:\\x", "C:x", ".. /x"}) {
            assertNull(ArchivePaths.inside(dir, n), () -> "\"" + n + "\"");
        }
        assertEquals("~" + java.io.File.separator + "game", ArchivePaths.shown(Path.of(System.getProperty("user.home"), "game")));
        assertTrue(ArchivePaths.staysInside("a..b/c"));
        assertFalse(ArchivePaths.staysInside("a/../b"));
    }
}
