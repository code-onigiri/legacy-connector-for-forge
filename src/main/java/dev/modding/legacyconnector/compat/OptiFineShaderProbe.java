package dev.modding.legacyconnector.compat;

import java.lang.invoke.MethodHandle;
import java.lang.invoke.MethodHandles;
import java.lang.invoke.MethodType;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * A legacy mod's "are OptiFine shaders on?" probe, answered from Iris (the shader pack renderer of 1.21.1), and nothing more.
 *
 * <p>Legacy mods change their rendering under a shader pack (an instancing renderer draws through the plain block entity renderer, a mod skips its
 * own post shader). They asked OptiFine, the shader renderer of their time. The loader ({@code OptiFineShaderProbes}) routes those questions here, in
 * any legacy class that holds the probe's constant:</p>
 * <ul>
 *   <li>{@code Class.forName("net.optifine.shaders.Shaders")}, read as "OptiFine with its shader code", then perhaps its {@code shaderPackLoaded} field:
 *       answered with {@link Shaders}, which has that one field;</li>
 *   <li>{@code Class.forName("optifine.OptiFineClassTransformer")}: answered with {@link ClassTransformer}, which has no member;</li>
 *   <li>{@code Class.forName("net.optifine.Config")} in a class that then asks {@code isShaders()}: answered with {@link Config}, which has that one
 *       method (a class that only checks whether {@code Config} exists means "OptiFine installed", and keeps finding it absent);</li>
 *   <li>{@code Package.getPackage("net.optifine")} or {@code ClassLoader.getDefinedPackage} with that name: a package;</li>
 *   <li>OptiFine's shader settings file, {@code optionsshaders.txt} in the game directory: a file the layer writes under its own folder, with the line
 *       the probe reads ({@code shaderPack=} Iris's pack, or {@code OFF}).</li>
 * </ul>
 * All of them answer "present" only while Iris has a shader pack on, and "absent" otherwise (without Iris: always), as they did without OptiFine. No
 * {@code net.optifine} class or package is defined: the stand-ins are this class's nested classes, with no member beyond what the probe reads, and
 * every other OptiFine class stays absent, so a mod that goes on to call OptiFine's rendering code finds it missing, as it would without OptiFine. One
 * line is logged per probing class.
 */
public final class OptiFineShaderProbe {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/OptiFineProbe");
    private static final Set<String> LOGGED = ConcurrentHashMap.newKeySet();
    static final String CONFIG = "net.optifine.Config";
    static final String SHADERS = "net.optifine.shaders.Shaders";
    static final String TRANSFORMER = "optifine.OptiFineClassTransformer";
    private static volatile MethodHandle packName;
    private static volatile boolean packNameResolved;

    private OptiFineShaderProbe() {}

    /** OptiFine's {@code net.optifine.Config} as far as the probe reads it. */
    public static final class Config {
        private Config() {}

        /** {@code Config.isShaders()}: a shader pack is on. */
        public static boolean isShaders() {
            return on();
        }
    }

    /** OptiFine's {@code net.optifine.shaders.Shaders} as far as the probe reads it. */
    public static final class Shaders {
        private Shaders() {}

        /** {@code Shaders.shaderPackLoaded}: a shader pack is on (set each time a probe asks; see {@link #on}). */
        public static volatile boolean shaderPackLoaded;
    }

    /** OptiFine's {@code optifine.OptiFineClassTransformer}, whose presence the probe checks. */
    public static final class ClassTransformer {
        private ClassTransformer() {}
    }

    /** A shader pack is on (Iris), else false (no Iris: no shader pack). Keeps {@link Shaders#shaderPackLoaded} current. */
    static boolean on() {
        Boolean on = IrisState.shadersOn();
        boolean b = on != null && on;
        Shaders.shaderPackLoaded = b;
        return b;
    }

    /** {@code Class.forName(name)} in a class holding a probe constant; {@code configProbe}: the class also asks {@code isShaders}. */
    public static Class<?> forName(String name, Class<?> caller, boolean configProbe) throws ClassNotFoundException {
        Class<?> answer = answer(name, caller, configProbe);
        return answer != null ? answer : Class.forName(name, true, loaderOf(caller));
    }

    /** {@code Class.forName(name, initialize, loader)} in a class holding a probe constant. */
    public static Class<?> forName(String name, boolean initialize, ClassLoader loader, Class<?> caller, boolean configProbe)
            throws ClassNotFoundException {
        Class<?> answer = answer(name, caller, configProbe);
        return answer != null ? answer : Class.forName(name, initialize, loader);
    }

    /** {@code Class.forName(name)} the translation had already sent to the layer's own lookup ({@code Early1201.classForName}). */
    public static Class<?> layerForName(String name, Class<?> caller, boolean configProbe) throws ClassNotFoundException {
        Class<?> answer = answer(name, caller, configProbe);
        return answer != null ? answer : Class.forName(name, true, loaderOf(caller));
    }

    private static Class<?> answer(String name, Class<?> caller, boolean configProbe) {
        Class<?> standIn = SHADERS.equals(name) ? Shaders.class : TRANSFORMER.equals(name) ? ClassTransformer.class
                : configProbe && CONFIG.equals(name) ? Config.class : null;
        if (standIn == null) return null;
        boolean on = on();
        log(caller, name, on);
        return on ? standIn : null;
    }

    /** {@code Package.getPackage(name)} in a class holding a probe constant: OptiFine's package while a shader pack is on. */
    @SuppressWarnings("deprecation")
    public static Package getPackage(String name, Class<?> caller) {
        Package answer = answerPackage(name, caller);
        return answer != null || isOptiFine(name) ? answer : Package.getPackage(name);
    }

    /** {@code loader.getDefinedPackage(name)} in a class holding a probe constant. */
    public static Package getDefinedPackage(ClassLoader loader, String name, Class<?> caller) {
        Package answer = answerPackage(name, caller);
        return answer != null || isOptiFine(name) ? answer : loader.getDefinedPackage(name);
    }

    private static boolean isOptiFine(String name) {
        return "net.optifine".equals(name) || "net.optifine.shaders".equals(name);
    }

    private static Package answerPackage(String name, Class<?> caller) {
        if (!isOptiFine(name)) return null;
        boolean on = on();
        log(caller, name, on);
        return on ? OptiFineShaderProbe.class.getPackage() : null;
    }

    /**
     * The name of OptiFine's shader settings file ({@code optionsshaders.txt}, read in the game directory) for a class that reads it: a file under the
     * layer's folder of the game directory, written now with the line the probe reads ({@code shaderPack=} Iris's pack, or {@code OFF} without one).
     */
    public static String optionsShadersFile(Class<?> caller) {
        String relative = ".legacyconnector/optionsshaders.txt";
        boolean on = on();
        try {
            Path file = net.minecraftforge.fml.loading.FMLPaths.GAMEDIR.get().resolve(relative);
            Files.createDirectories(file.getParent());
            Files.writeString(file, "shaderPack=" + (on ? currentPackName() : "OFF") + "\n", StandardCharsets.UTF_8);
        } catch (Exception | LinkageError e) {
            return "optionsshaders.txt";
        }
        log(caller, "optionsshaders.txt", on);
        return relative;
    }

    /** Iris's pack ({@code Iris.getCurrentPackName()}), or a name that is neither {@code OFF} nor {@code (internal)}. */
    private static String currentPackName() {
        if (!packNameResolved) {
            try {
                packName = MethodHandles.publicLookup().findStatic(Class.forName("net.irisshaders.iris.Iris"), "getCurrentPackName",
                        MethodType.methodType(String.class));
            } catch (Throwable t) {
                packName = null;
            }
            packNameResolved = true;
        }
        try {
            String name = packName == null ? null : (String) packName.invoke();
            return name == null || name.isBlank() || name.equals("OFF") || name.equals("(internal)") ? "iris" : name;
        } catch (Throwable t) {
            return "iris";
        }
    }

    private static ClassLoader loaderOf(Class<?> caller) {
        ClassLoader l = caller == null ? null : caller.getClassLoader();
        return l != null ? l : OptiFineShaderProbe.class.getClassLoader();
    }

    private static void log(Class<?> caller, String asked, boolean on) {
        String who = caller == null ? "?" : caller.getName();
        if (LOGGED.add(who)) {
            LOG.info("Legacy class {} asked whether OptiFine shaders are on ({}): {}", who, asked, on ? "answered from Iris, a shader pack is on"
                    : IrisState.installed() ? "answered from Iris, no shader pack" : "no (Iris is not installed)");
        }
    }
}
