package dev.modding.legacyconnector.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.io.File;
import java.nio.file.Path;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import dev.modding.legacyconnector.loader.ArchivePaths;

class SafePathsTest {
    private static final String[] GOOD = {"x", "village/house.nbt", "a..b/c", "a\\b.dat", "mod:name.dat", "./x"};
    private static final String[] BAD = {null, "", " ", "..", "../x", "a/../../x", "a/../b", "a\\..\\..\\x", "/x", "\\x", "\\\\host\\x", "C:\\x", "C:x", ".. /x", "x\0"};

    @Test
    void namesBelowAFolderAreKeptAndOthersRefused(@TempDir Path dir) {
        for (String n : GOOD) assertEquals(new File("data", n), SafePaths.inside(new File("data"), n));
        assertEquals(dir.resolve("village/house.nbt"), SafePaths.inside(dir, "village/house.nbt"));
        for (String n : BAD) {
            // new File(folder, "/x") is below the folder: mods wrote names like that
            File file = SafePaths.inside(new File("data"), n);
            if (n != null && n.matches("[/\\\\]+[^/\\\\].*")) assertEquals(new File("data", n), file);
            else assertNull(file, () -> "\"" + n + "\"");
            assertNull(SafePaths.inside(dir, n), () -> "\"" + n + "\"");
        }
        assertEquals(new File("data", "village.dat"), SafePaths.insideOrFlat(new File("data"), "village.dat"));
        assertEquals(new File("data", ".._.._x.dat"), SafePaths.insideOrFlat(new File("data"), "../../x.dat"));
    }

    @Test
    void theLoaderHasTheSameRule() {
        for (String[] names : new String[][] {GOOD, BAD}) {
            for (String n : names) assertEquals(ArchivePaths.staysInside(n), SafePaths.staysInside(n), () -> "\"" + n + "\"");
        }
    }
}
