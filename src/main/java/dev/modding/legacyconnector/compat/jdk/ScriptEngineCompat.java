package dev.modding.legacyconnector.compat.jdk;

import java.util.ArrayList;
import java.util.List;
import javax.script.ScriptContext;
import javax.script.ScriptEngine;
import javax.script.ScriptEngineFactory;
import javax.script.ScriptEngineManager;
import org.openjdk.nashorn.api.scripting.NashornScriptEngineFactory;

/**
 * Restores Java 8's lookups of its JavaScript engine (Nashorn), which the game ships as a library that a mod's {@code ScriptEngineManager} does not
 * find through the module service loader. What the manager itself finds (an engine a mod registered) wins; else the game's Nashorn answers the names
 * ({@code nashorn}, {@code js}, {@code JavaScript}, {@code ECMAScript}, ...), the extension and the MIME types it had in Java 8. Reached through
 * {@code JavaCompatRedirects} (shim versions) and {@code forward/1.20.1/mc-calls.tsv} (1.13.2 to 1.20.1).
 */
public final class ScriptEngineCompat {
    private static final StackWalker WALKER = StackWalker.getInstance(StackWalker.Option.RETAIN_CLASS_REFERENCE);
    private ScriptEngineCompat() {}

    public static ScriptEngine getEngineByName(ScriptEngineManager manager, String name) {
        ScriptEngine found = manager.getEngineByName(name);
        if (found != null) return found;
        NashornScriptEngineFactory factory = new NashornScriptEngineFactory();
        return "nashorn".equalsIgnoreCase(name) || factory.getNames().contains(name) ? engine(factory, manager, WALKER.getCallerClass()) : null;
    }

    public static ScriptEngine getEngineByExtension(ScriptEngineManager manager, String extension) {
        ScriptEngine found = manager.getEngineByExtension(extension);
        if (found != null) return found;
        NashornScriptEngineFactory factory = new NashornScriptEngineFactory();
        return factory.getExtensions().contains(extension) ? engine(factory, manager, WALKER.getCallerClass()) : null;
    }

    public static ScriptEngine getEngineByMimeType(ScriptEngineManager manager, String mimeType) {
        ScriptEngine found = manager.getEngineByMimeType(mimeType);
        if (found != null) return found;
        NashornScriptEngineFactory factory = new NashornScriptEngineFactory();
        return factory.getMimeTypes().contains(mimeType) ? engine(factory, manager, WALKER.getCallerClass()) : null;
    }

    /** The manager's factories, with Nashorn's when none of them runs JavaScript. */
    public static List<ScriptEngineFactory> getEngineFactories(ScriptEngineManager manager) {
        List<ScriptEngineFactory> found = manager.getEngineFactories();
        for (ScriptEngineFactory f : found) if (f.getNames().contains("javascript")) return found;
        List<ScriptEngineFactory> all = new ArrayList<>(found);
        all.add(new NashornScriptEngineFactory());
        return all;
    }

    private static ScriptEngine engine(NashornScriptEngineFactory factory, ScriptEngineManager manager, Class<?> caller) {
        // Java.type must resolve the translated mod's own classes, not just the connector module.
        ScriptEngine engine = factory.getScriptEngine(new String[0], caller.getClassLoader());
        engine.setBindings(manager.getBindings(), ScriptContext.GLOBAL_SCOPE);   // as the manager does for an engine it finds
        return engine;
    }
}
