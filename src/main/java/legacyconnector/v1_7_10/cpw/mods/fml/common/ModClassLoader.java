package legacyconnector.v1_7_10.cpw.mods.fml.common;

import java.io.File;
import java.net.MalformedURLException;
import java.net.URL;
import java.net.URLClassLoader;
import java.util.ArrayList;
import java.util.List;

/**
 * FML's class loader of mods. Legacy mods are loaded by the game's class loader here, so this one delegates to it;
 * files added to it (libraries a mod downloads) are searched after the game's classes. Classpath scanners need the
 * translated jars of this legacy family, not modern Minecraft or the unmodified classes in the mods folder.
 */
public class ModClassLoader extends URLClassLoader {
    private static final List<String> STANDARD_LIBRARIES = List.of("jinput.jar", "lwjgl.jar", "lwjgl_util.jar", "rt.jar");
    private final List<File> mcc$added = new ArrayList<>();

    public ModClassLoader(ClassLoader parent) {
        super(new URL[0], parent);
    }

    public void addFile(File modFile) throws MalformedURLException {
        if (modFile == null) return;
        mcc$added.add(modFile);
        addURL(modFile.toURI().toURL());
    }

    @Override
    public Class<?> loadClass(String name) throws ClassNotFoundException {
        return super.loadClass(name);
    }

    public File[] getParentSources() {
        return dev.modding.legacyconnector.core.LegacyMods.ordered().stream()
                .filter(mod -> "1.7.10".equals(dev.modding.legacyconnector.core.LegacyMods.family(mod.version)))
                .map(mod -> mod.sourceFile().toFile()).distinct().toArray(File[]::new);
    }

    public List<String> getDefaultLibraries() {
        return STANDARD_LIBRARIES;
    }

    public boolean isDefaultLibrary(File file) {
        return file != null && STANDARD_LIBRARIES.contains(file.getName());
    }

    public void clearNegativeCacheFor(java.util.Set<String> classList) {
    }

    public URL[] getParentURLs() {
        File[] sources = getParentSources();
        URL[] urls = new URL[sources.length];
        try {
            for (int i = 0; i < sources.length; i++) urls[i] = sources[i].toURI().toURL();
        } catch (MalformedURLException e) {
            throw new IllegalStateException(e);
        }
        return urls;
    }
}
