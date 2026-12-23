package dev.modding.legacyconnector.core;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import org.junit.jupiter.api.Test;

/** A mod that dies on a class of a library its bundled DepLoader used to download names that library instead of a bare NoClassDefFoundError. */
class DownloadedLibraryHintTest {
    @Test
    void aMissingCodeChickenLibClassNamesTheLibrary() {
        String why = LegacyModException.downloadedLibrary(new NoClassDefFoundError("codechicken/lib/vec/Cuboid6"));
        assertNotNull(why);
        assertTrue(why.startsWith("needs CodeChickenLib"), why);
        assertTrue(why.contains("codechicken.lib.vec.Cuboid6"), why);
    }

    @Test
    void otherClassesAndOtherErrorsAreNotJudged() {
        assertNull(LegacyModException.downloadedLibrary(new NoClassDefFoundError("some/other/Thing")));
        assertNull(LegacyModException.downloadedLibrary(new NoSuchMethodError("codechicken/lib/vec/Cuboid6.x")));
    }
}
