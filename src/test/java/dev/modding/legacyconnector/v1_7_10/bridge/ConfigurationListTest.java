package dev.modding.legacyconnector.v1_7_10.bridge;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;

import java.nio.file.Files;
import java.nio.file.Path;
import legacyconnector.v1_7_10.net.minecraftforge.common.config.Configuration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

public class ConfigurationListTest {
    @TempDir
    Path dir;

    // GTNH's ExtraUtilities.cfg: with no entry at all, the mod turns its QED off
    @Test
    void aBlankLineInAListIsAnEmptyEntry() throws Exception {
        Path file = Files.writeString(dir.resolve("ExtraUtilities.cfg"), "qedcrafting {\n    S:QEDItems <\n        \n     >\n}\n");
        var config = new Configuration(file.toFile());
        config.load();
        assertArrayEquals(new String[] {""}, config.get("qedcrafting", "QEDItems", new String[] {"a"}).getStringList());

        config.save();
        var again = new Configuration(file.toFile());
        again.load();
        assertArrayEquals(new String[] {""}, again.get("qedcrafting", "QEDItems", new String[] {"a"}).getStringList());
    }
}
