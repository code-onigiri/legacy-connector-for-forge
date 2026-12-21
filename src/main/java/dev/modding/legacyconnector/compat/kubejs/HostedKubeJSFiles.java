package dev.modding.legacyconnector.compat.kubejs;

import java.nio.file.Path;
import java.util.Set;
import java.util.function.Predicate;

import net.minecraftforge.forgespi.language.IModInfo;
import net.minecraftforge.forgespi.locating.IModFile;

/**
 * A hosted (translated 1.18.2-1.20.1) KubeJS reads {@code kubejs.plugins.txt} and {@code kubejs.classfilter.txt} from every mod's file
 * ({@code Mod.findResource} through Architectury: {@code IModFile.findResource}). The files of native 1.21.1 mods, the layer's own jar included,
 * name plugins and class rules for the native KubeJS (another plugin API: {@code dev.latvian.mods.kubejs.plugin.KubeJSPlugin}), which the hosted
 * one cannot load ("Failed to load plugin ... NoClassDefFoundError"). For translated code, those two files of a native mod's file are absent;
 * every other resource, and the files of translated mods, answer as before.
 */
public final class HostedKubeJSFiles {
    private static final Set<String> NATIVE_ONLY = Set.of("kubejs.plugins.txt", "kubejs.classfilter.txt");

    private HostedKubeJSFiles() {
    }

    /** {@code modFile.findResource(path...)} called by translated code. */
    public static Path findResource(IModFile file, String... path) {
        // a translated mod: one of the in-place pipeline (1.18.2-1.20.1, the hosted KubeJS itself) or of a shim family
        return findResource(file, id -> dev.modding.legacyconnector.core.LegacyMods.find(id) != null, path);
    }

    static Path findResource(IModFile file, Predicate<String> legacyId, String... path) {
        if (path != null && path.length == 1 && NATIVE_ONLY.contains(path[0]) && !translated(file, legacyId)) {
            // a path inside the file that does not exist: callers check Files.exists, as for a file without the resource
            return file.findResource("META-INF", "legacyconnector-hidden", path[0]);
        }
        return file.findResource(path);
    }

    private static boolean translated(IModFile file, Predicate<String> legacyId) {
        var modFileInfo = file.getModFileInfo();
        if (modFileInfo == null || modFileInfo.getMods() == null) return false;
        for (IModInfo info : modFileInfo.getMods()) {
            if (legacyId.test(info.getModId())) return true;
        }
        return false;
    }
}
