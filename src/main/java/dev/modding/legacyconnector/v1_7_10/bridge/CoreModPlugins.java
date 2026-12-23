package dev.modding.legacyconnector.v1_7_10.bridge;

import java.io.File;
import java.io.InputStream;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import legacyconnector.v1_7_10.cpw.mods.fml.relauncher.IFMLCallHook;
import legacyconnector.v1_7_10.cpw.mods.fml.relauncher.IFMLLoadingPlugin;
import net.minecraftforge.fml.loading.FMLPaths;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Constructs legacy coremod plugins the way FML did before mods loaded: the plugin is instantiated, gets its
 * injectData, and its setup hook runs. Many mods check that their coremod was loaded (or are configured by it).
 * Their class transformers already ran over the legacy mod classes before translation (LegacyCoreModTransformers);
 * those aimed at 1.7.10 Minecraft classes have nothing to patch.
 */
public final class CoreModPlugins {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/CoreMods");
    private static final String RESOURCE = "META-INF/legacyconnector-coremod.txt";
    private static boolean ran;
    /**
     * Coremods that are nothing but a patch of 1.7.10's own classes, which does not happen here: their mods count as not installed. Player API
     * adds its methods to the player classes and throws at the first registration when they are missing, so Galacticraft, which registers only
     * if {@code isModLoaded("PlayerAPI")}, stopped in preInit, and GregTech and the add-ons that need its items after it.
     */
    private static final Set<String> WITHOUT_EFFECT = Set.of("api.player.forge.PlayerAPIPlugin");

    /**
     * Coremods whose constructor stops on the libraries' versions, or downloads more of them: both are the connector's own business. Their mod
     * still reads what FML injected (GTNHLib's preInit asks whether the game is obfuscated), so they get that without being constructed.
     */
    private static final Set<String> DATA_ONLY = Set.of("com.gtnewhorizon.gtnhlib.core.GTNHLibCore");

    /**
     * Coremods that only repair a library of 1.7.10's the game no longer has: Healer takes the JNDI lookup (CVE-2021-44228) out of
     * log4j 2.0-beta9, reaching into that version's classes. The game's log4j has no such lookup by default.
     */
    private static final Set<String> NOT_NEEDED = Set.of("net.glease.healer.Healer");

    private CoreModPlugins() {}

    public static synchronized void runAll(ClassLoader loader) {
        if (ran) return;
        ran = true;
        Set<String> classes = new LinkedHashSet<>();
        Map<String, String> versions = new HashMap<>(); // plugin class -> Minecraft version of its jar
        try {
            var urls = loader.getResources(RESOURCE);
            while (urls.hasMoreElements()) {
                URL url = urls.nextElement();
                try (InputStream in = url.openStream()) {
                    // first line: the plugin class; optional second line: the Minecraft version of its jar
                    String[] lines = new String(in.readAllBytes(), StandardCharsets.UTF_8).trim().split("\\R");
                    String name = lines[0].trim();
                    // a plugin of a jar whose version runs on another platform (1.12.2) is constructed by that platform's runner: once, as FML did
                    boolean other = lines.length > 1 && !lines[1].isBlank()
                            && !"1.7.10".equals(dev.modding.legacyconnector.core.LegacyMods.family(lines[1].trim()));
                    if (!name.isEmpty() && !other) {
                        classes.add(name);
                        if (lines.length > 1 && !lines[1].isBlank()) versions.put(name, lines[1].trim());
                    }
                }
            }
        } catch (Exception e) {
            LOG.warn("Could not list legacy coremods: {}", e.toString());
        }
        List<Object> plugins = new ArrayList<>();
        File gameDir = FMLPaths.GAMEDIR.get().toFile();
        // Plugins may show download dialogs (CodeChickenCore's DepLoader); there is no one to answer them.
        System.setProperty("java.awt.headless", "true");
        // As FML: every plugin is constructed first; then, by sorting index, each is set up (plugins check each
        // other's state there, e.g. OpenBlocks requires OpenModsLib's plugin to have run).
        List<Object[]> constructed = new ArrayList<>();
        for (String name : classes) {
            if (NOT_NEEDED.contains(name)) {
                LOG.info("Legacy coremod {} is not needed with this game's libraries; skipped", name);
                continue;
            }
            timed(name, loader, () -> {
                legacyconnector.v1_7_10.cpw.mods.fml.relauncher.FMLInjectionData.mcc$setMcVersion(versions.getOrDefault(name, "1.7.10"));
                Class<?> cls = Class.forName(name, true, loader);
                if (DATA_ONLY.contains(name)) {
                    var unsafe = sun.misc.Unsafe.class.getDeclaredField("theUnsafe");
                    unsafe.setAccessible(true);
                    ((IFMLLoadingPlugin) ((sun.misc.Unsafe) unsafe.get(null)).allocateInstance(cls)).injectData(baseData(gameDir, cls));
                    LOG.info("Legacy coremod {} only got FML's data", name);
                    return;
                }
                Object plugin = cls.getDeclaredConstructor().newInstance();
                var index = cls.getAnnotation(IFMLLoadingPlugin.SortingIndex.class);
                synchronized (plugins) {
                    plugins.add(plugin);
                    constructed.add(new Object[] {name, plugin, index == null ? 0 : index.value()});
                }
            });
        }
        List<Object[]> ordered;
        synchronized (plugins) {
            ordered = new ArrayList<>(constructed);
        }
        ordered.sort(java.util.Comparator.comparingInt(o -> (Integer) o[2]));
        for (Object[] o : ordered) {
            String name = (String) o[0];
            timed(name, loader, () -> {
                legacyconnector.v1_7_10.cpw.mods.fml.relauncher.FMLInjectionData.mcc$setMcVersion(versions.getOrDefault(name, "1.7.10"));
                setUp(name, o[1], loader, gameDir, plugins);
            });
        }
        askMixins(ordered, loader);
    }

    /**
     * GTNH Mixins asked every early mixin loader for its mixins once the coremods were there, and mods read their configuration in that call
     * (Et Futurum's {@code getMixins} starts with {@code initConfigs}). The loader layer asks too, but in its own class loader: the game's copy
     * of the configuration kept its zeros, so Et Futurum took each of its blocks for disabled and registered none, without an error. The
     * answers are not used here.
     */
    private static void askMixins(List<Object[]> ordered, ClassLoader loader) {
        Set<String> names = new LinkedHashSet<>();
        for (Object[] o : ordered) names.add((String) o[0]);
        for (Object[] o : ordered) {
            if (!(o[1] instanceof legacyconnector.v1_7_10.com.gtnewhorizon.gtnhmixins.IEarlyMixinLoader early)) continue;
            timed((String) o[0], loader, () -> {
                try {
                    early.getMixins(new LinkedHashSet<>(names));
                } catch (org.spongepowered.asm.mixin.transformer.throwables.IllegalClassLoadError e) {
                    // the list is an enum in the mod's own mixin package, which Mixin keeps closed once the configs are read; nothing is lost
                    LOG.debug("Legacy coremod {} keeps its list of mixins in its mixin package: {}", o[0], e.getMessage());
                }
            });
        }
    }

    private interface Step {
        void run() throws Throwable;
    }

    /** One step of a plugin, on its own thread with a time limit: a network wait must not block startup. */
    private static void timed(String name, ClassLoader loader, Step step) {
        Thread worker = new Thread(() -> {
            try {
                step.run();
            } catch (Throwable t) {
                Throwable root = t;
                while ((root instanceof java.lang.reflect.InvocationTargetException || root instanceof ExceptionInInitializerError)
                        && root.getCause() != null) root = root.getCause();
                LOG.warn("Legacy coremod {} could not be loaded: {}", name, root.toString(), root);
            }
        }, "Legacy Connector coremod " + name);
        worker.setDaemon(true);
        worker.setContextClassLoader(loader);
        worker.start();
        try {
            worker.join(30_000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return;
        }
        if (worker.isAlive()) LOG.warn("Legacy coremod {} is still running after 30 s; continuing without waiting for it", name);
    }

    private static void setUp(String name, Object plugin, ClassLoader loader, File gameDir, List<Object> plugins) throws Throwable {
        if (!(plugin instanceof IFMLLoadingPlugin p)) return;
        Class<?> cls = plugin.getClass();
        // As FML: the transformers exist before injectData, which may configure them. They were already applied to
        // the legacy classes before translation; these instances only serve the plugin's own code.
        String[] transformers = p.getASMTransformerClass();
        if (transformers != null) for (String t : transformers) {
            if (t == null || t.isBlank()) continue;
            try {
                Object instance = Class.forName(t.trim(), true, loader).getDeclaredConstructor().newInstance();
                // Mods ask the launch class loader whether their transformer is installed (anti-tamper checks).
                if (instance instanceof legacyconnector.v1_7_10.net.minecraft.launchwrapper.IClassTransformer ct) {
                    legacyconnector.v1_7_10.net.minecraft.launchwrapper.Launch.classLoader.getTransformers().add(ct);
                }
            } catch (Throwable e) {
                LOG.debug("Legacy coremod {}: transformer {} could not be created: {}", name, t, e.toString());
            }
        }
        Map<String, Object> data = baseData(gameDir, cls);
        data.put("coremodList", plugins);
        p.injectData(data);
        // FML registered the plugin's mod container as a mod: mods check isModLoaded("<its id>").
        String containerClass = p.getModContainerClass();
        if (containerClass != null && !containerClass.isEmpty() && !WITHOUT_EFFECT.contains(name)) {
            Object container = containerClass.equals(cls.getName()) ? plugin
                    : Class.forName(containerClass, true, loader).getDeclaredConstructor().newInstance();
            if (container instanceof legacyconnector.v1_7_10.cpw.mods.fml.common.ModContainer mc) {
                if (mc instanceof legacyconnector.v1_7_10.cpw.mods.fml.common.DummyModContainer d && d.mcc$source == null) d.mcc$source = location(cls);
                legacyconnector.v1_7_10.cpw.mods.fml.common.Loader.mcc$addCoreModContainer(mc);
                // A coremod-only jar is a GAMELIBRARY: neither Forge's mod pack nor prepareContainers sees it.
                File source = mc.getSource();
                if (source != null && dev.modding.legacyconnector.core.LegacyMods.ordered().stream()
                        .noneMatch(mod -> mod.sourceFile().equals(source.toPath()) || mod.originalFile().equals(source.toPath()))) {
                    legacyconnector.v1_7_10.cpw.mods.fml.common.registry.LanguageRegistry.mcc$loadLanguagesFor(source.toPath());
                    legacyconnector.v1_7_10.cpw.mods.fml.common.FMLCommonHandler.instance().addModToResourcePack(mc);
                }
                legacyconnector.v1_7_10.cpw.mods.fml.common.Loader.mcc$registerCoreModBus(mc);
            }
        }
        String setup = p.getSetupClass();
        if (setup != null && !setup.isEmpty()) {
            Object hook = Class.forName(setup, true, loader).getDeclaredConstructor().newInstance();
            if (hook instanceof IFMLCallHook h) {
                Map<String, Object> hookData = baseData(gameDir, cls);
                hookData.put("classLoader", legacyconnector.v1_7_10.net.minecraft.launchwrapper.Launch.classLoader);
                hookData.put("deobfuscationFileName", null);
                h.injectData(hookData);
                h.call();
            }
        }
        LOG.info("Legacy coremod {} loaded", name);
    }

    private static Map<String, Object> baseData(File gameDir, Class<?> plugin) {
        Map<String, Object> data = new HashMap<>();
        data.put("mcLocation", gameDir);
        // A production environment (translated code uses MCP names; string SRG names are renamed at translation).
        data.put("runtimeDeobfuscationEnabled", Boolean.TRUE);
        data.put("coremodLocation", location(plugin));
        return data;
    }

    private static File location(Class<?> cls) {
        try {
            var src = cls.getProtectionDomain().getCodeSource();
            if (src == null || src.getLocation() == null) return null;
            var uri = dev.modding.legacyconnector.compat.jdk.ResourceCompat.fileLocation(src).toURI();
            return "file".equals(uri.getScheme()) ? new File(uri) : null;
        } catch (Exception e) {
            return null;
        }
    }
}
