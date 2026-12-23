package dev.modding.legacyconnector.compat.jdk;

import static org.junit.jupiter.api.Assertions.*;

import java.net.URI;
import org.junit.jupiter.api.Test;

class ResourceCompatPathTest {
    @Test
    void aJarLocationHasThePathOfItsJar() {
        assertEquals("/C:/my mods/a.jar", ResourceCompat.getPath(URI.create("jar:file:/C:/my%20mods/a.jar!/")));
        assertEquals("/mods/a.jar", ResourceCompat.getPath(URI.create("jar:file:/mods/a.jar!/assets/x.ogg")));
    }

    @Test
    void otherUrisAnswerAsBefore() {
        assertEquals("/a b", ResourceCompat.getPath(URI.create("file:/a%20b")));
        assertNull(ResourceCompat.getPath(URI.create("mailto:nobody")));
    }
}
