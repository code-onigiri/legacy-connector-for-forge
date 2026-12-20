package dev.modding.legacyconnector.compat.kubejs;

import dev.latvian.mods.rhino.Context;
import dev.latvian.mods.rhino.Function;
import dev.latvian.mods.rhino.RhinoException;
import dev.latvian.mods.rhino.Scriptable;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * The script binding {@code LegacyZen} of translated ZenScript files (see {@code zen/ZenTranslator}): each file registers itself with
 * {@link #script}; {@link #runAll} then runs the bodies in CraftTweaker's order (higher {@code #priority} first, then by path), each with
 * a fresh {@link Z}, and collects what they asked for in {@link ZenChanges}.
 *
 * <p>{@code #modloaded a b} skips a file unless every listed mod is loaded. {@code #loader}: CraftTweaker 4 ran a file only in the
 * loaders it names ({@code crafttweaker} when none is named); only that recipe-time loader exists here, so files for others
 * ({@code contenttweaker}, {@code preinit}, ...) are skipped and listed. {@code #norun} files never register a body
 * ({@link #skipped}).
 */
public final class LegacyZen {
    /** A registered file. */
    record Entry(String version, String path, int priority, String loader, List<String> modloaded, Function body,
                 boolean ignoreBracketErrors) {}

    private final ZenHost host;
    private final List<Entry> entries = new ArrayList<>();
    private final Map<String, String> skippedFiles = new HashMap<>();
    private final Map<String, Object> statics = new HashMap<>();
    private final Map<String, Object> globals = new HashMap<>();
    private ZenChanges changes = new ZenChanges();
    private int run;
    private boolean quiet;

    public LegacyZen(ZenHost host) {
        this.host = host;
        this.silent = silent(host);
    }

    ZenHost host() {
        return quiet ? silent : host;
    }

    /** The host without log lines, for the startup pass. */
    private final ZenHost silent;

    private static ZenHost silent(ZenHost host) {
        return (ZenHost) java.lang.reflect.Proxy.newProxyInstance(ZenHost.class.getClassLoader(), new Class<?>[] {ZenHost.class},
            (proxy, method, args) -> {
                if (method.getName().equals("log")) return null;
                try {
                    return method.invoke(host, args);
                } catch (java.lang.reflect.InvocationTargetException e) {
                    throw e.getCause();
                }
            });
    }

    ZenChanges changes() {
        return changes;
    }

    Map<String, Object> statics() {
        return statics;
    }

    Map<String, Object> globals() {
        return globals;
    }

    int run() {
        return run;
    }

    /** True in the startup pass ({@link #runQuiet}): no add-on calls, no log lines. */
    boolean quiet() {
        return quiet;
    }

    // ------------------------------------------------------------------ called by translated files

    public void script(String version, String path, Object priority, Object loader, Object modloaded, Function body) {
        script(version, path, priority, loader, modloaded, body, false);
    }

    public void script(String version, String path, Object priority, Object loader, Object modloaded, Function body,
                       boolean ignoreBracketErrors) {
        List<String> mods = new ArrayList<>();
        for (Object o : Z.args(modloaded)) mods.add(Z.str(o));
        Object l = Z.norm(loader);
        entries.add(new Entry(Z.str(version), Z.str(path), Z.toInt(priority), l == null ? null : Z.str(l), mods, body,
                ignoreBracketErrors));
    }

    /** A {@code #norun} file. */
    public void skipped(String version, String path) {
        skippedFiles.put(Z.str(version) + "/" + Z.str(path), "#norun");
    }

    // ------------------------------------------------------------------ running

    /** The registered files in run order: higher priority first, then version folder, then path. */
    List<Entry> ordered() {
        List<Entry> out = new ArrayList<>(entries);
        out.sort(Comparator.comparingInt((Entry e) -> -e.priority()).thenComparing(Entry::version, LegacyZen::compareVersions)
                .thenComparing(Entry::path));
        return out;
    }

    private static int compareVersions(String a, String b) {
        // 1.7.10 before 1.12.2
        String[] x = a.split("\\."), y = b.split("\\.");
        for (int i = 0; i < Math.min(x.length, y.length); i++) {
            int c = Integer.compare(parse(x[i]), parse(y[i]));
            if (c != 0) return c;
        }
        return Integer.compare(x.length, y.length);
    }

    private static int parse(String s) {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            return 0;
        }
    }

    /**
     * Runs every registered file once, in order, and returns what they asked for. Add-on actions of the previous run are undone first
     * ({@link ZenAddons#beginRun}). A failing file is logged and the next one still runs.
     */
    public ZenChanges runAll(Context cx) {
        changes = new ZenChanges();
        statics.clear();
        globals.clear();
        ZenAddons.beginRun();
        run = ZenAddons.runs();
        try {
            changes.skipped.putAll(skippedFiles);
            for (Entry e : ordered()) {
                String file = e.version() + "/" + e.path();
                String why = skipReason(e);
                if (why != null) {
                    changes.skipped.put(file, why);
                    continue;
                }
                Scriptable scope = e.body().getParentScope();
                Z z = new Z(this, e.version(), e.path(), e.ignoreBracketErrors(), cx, scope);
                try {
                    e.body().call(cx, scope, scope, new Object[] {Context.javaToJS(cx, z, scope)});
                    changes.ran.add(file);
                } catch (RhinoException ex) {
                    String where = ex.lineNumber() > 0 ? " (translated line " + ex.lineNumber() + ")" : "";
                    changes.errors.add(file + ": " + ex.getMessage() + where);
                    host.log("error", file + ": script failed" + where + ": " + ex.getMessage());
                    changes.ran.add(file);
                } catch (RuntimeException | StackOverflowError ex) {
                    changes.errors.add(file + ": " + ex);
                    host.log("error", file + ": script failed: " + ex);
                    changes.ran.add(file);
                }
            }
        } finally {
            ZenAddons.endRun();
        }
        return changes;
    }

    /**
     * The startup pass: runs every file once without add-on calls, expansions or log lines and returns what it asked for; only the item
     * properties of the result are used ({@code ZenProperties}: the items' default components). The server run later does the rest.
     */
    public ZenChanges runQuiet(Context cx) {
        changes = new ZenChanges();
        statics.clear();
        globals.clear();
        quiet = true;
        try {
            for (Entry e : ordered()) {
                if (skipReason(e) != null) continue;
                Scriptable scope = e.body().getParentScope();
                Z z = new Z(this, e.version(), e.path(), e.ignoreBracketErrors(), cx, scope);
                try {
                    e.body().call(cx, scope, scope, new Object[] {Context.javaToJS(cx, z, scope)});
                } catch (RuntimeException | StackOverflowError ex) {
                    changes.errors.add(e.version() + "/" + e.path() + ": " + ex);
                }
            }
        } finally {
            quiet = false;
        }
        return changes;
    }

    private String skipReason(Entry e) {
        if (e.loader() != null && e.version().startsWith("1.12")) {
            boolean crafttweaker = false;
            for (String l : e.loader().trim().split("[\\s,]+")) crafttweaker |= l.equals("crafttweaker");
            if (!crafttweaker) return "#loader " + e.loader() + " (only CraftTweaker's recipe-time loader runs here)";
        }
        for (String mod : e.modloaded()) {
            if (!host.modLoaded(mod)) return "#modloaded " + mod + " (not loaded)";
        }
        return null;
    }

    /** The registered files, for reports. */
    public int registered() {
        return entries.size();
    }
}
