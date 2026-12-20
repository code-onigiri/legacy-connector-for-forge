package dev.modding.legacyconnector.v1_12_2.bridge;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import dev.modding.legacyconnector.core.LegacyModRecord;
import dev.modding.legacyconnector.core.LegacyMods;

/** Sources for legacy tools that index class files directly. The installed sources contain SRG descriptors,
 * while the running classes and their optional members come from the translated jars. */
public final class LegacyClasspath1122 {
    public static List<Path> translatedSources(Path modsDirectory) {
        return LegacyMods.all().stream().filter(mod -> mod.version.equals("1.12.2"))
                .map(LegacyModRecord::sourceFile).filter(Files::isRegularFile).distinct().toList();
    }

    private LegacyClasspath1122() {}
}
