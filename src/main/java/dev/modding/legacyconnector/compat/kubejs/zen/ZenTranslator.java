package dev.modding.legacyconnector.compat.kubejs.zen;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Translates a legacy ZenScript file (MineTweaker 3 for Minecraft 1.7.10, CraftTweaker 4 for 1.12.2) into a JavaScript file
 * for KubeJS 7's Rhino. Pure Java: no game, loader or KubeJS types.
 *
 * <p>Output contract (implemented by the runtime object {@code LegacyZen} and the per-script helper {@code Z}):
 * <pre>
 * // legacy-scripts/&lt;version&gt;/&lt;relPath&gt;, translated by Legacy Connector
 * LegacyZen.script(version, relPath, priority, loader|null, [modloaded ids], function (Z) { ... }[, true]);
 * </pre>
 * The trailing {@code true} is {@code #ignoreBracketErrors}; a {@code #norun} file becomes {@code LegacyZen.skipped(version,
 * relPath)}. Inside the body: {@code Z.bracket(raw)}, {@code Z.global(name)}, {@code Z.import(path)}, {@code Z.get/set/call},
 * {@code Z.invoke(fn, args)}, {@code Z.index/setIndex}, {@code Z.op(op, a, b)} for every binary operator (also {@code ".."} for
 * a range outside a for loop and {@code "instanceof"} with the type name as the right operand), {@code Z.op1("-", a)},
 * {@code Z.truthy(x)}, {@code Z.cast(v, type)} (also applied to typed declarations), {@code Z.map(entries)},
 * {@code Z.iter(e)}, {@code Z.entries(e)} (pairs of index/key and value), {@code Z.setStatic(relPath, name, value)} (file
 * statics, and also the file's functions and zenClasses, which CraftTweaker 4 exposes as {@code scripts.<file>.<name>}),
 * {@code Z.setGlobal(name, value)} and {@code Z.unsupported(text, line)} in place of a statement that could not be
 * translated. A zenClass becomes a factory function that works both with and without {@code new}; its instances are plain
 * JavaScript objects, so {@code Z.get/set/call} must accept those too.
 */
public final class ZenTranslator {

    /** A problem in the source: the 1-based ZenScript line and a message that starts with its kind ("parse error: ..."). */
    public record Diagnostic(int line, String message) {
        /** The kind: the message text before the first ':'. */
        public String kind() {
            int i = message.indexOf(':');
            return i < 0 ? message : message.substring(0, i);
        }
    }

    public record Result(String js, List<Diagnostic> diagnostics) {
    }

    private ZenTranslator() {
    }

    /**
     * Translates one file. Never throws: an untranslatable statement becomes a diagnostic plus a {@code Z.unsupported} call
     * and the rest of the file is still translated.
     *
     * @param version "1.7.10" or "1.12.2"
     * @param relPath the file's path below the scripts folder, with forward slashes (used in the header and for statics)
     */
    public static Result translate(String source, String version, String relPath) {
        String src = source == null ? "" : source.replace("\r\n", "\n").replace('\r', '\n');
        if (!src.isEmpty() && src.charAt(0) == '﻿') {
            src = src.substring(1);
        }
        String v = version == null ? "" : version;
        String rel = relPath == null ? "" : relPath.replace('\\', '/');
        List<Diagnostic> diagnostics = new ArrayList<>();
        String js;
        try {
            ZenAst.File file = ZenParser.parse(src, diagnostics);
            if (file.preprocessors().stream().anyMatch(p -> p.name().equals("norun"))) {
                diagnostics.clear(); // never runs, as in CraftTweaker: its syntax does not matter
            }
            js =new ZenEmitter(src, v, rel, diagnostics).emit(file);
        } catch (RuntimeException | StackOverflowError e) {
            diagnostics.add(new Diagnostic(0, "internal error: " + e));
            js = "// legacy-scripts/" + v + "/" + rel + ", translated by Legacy Connector\n"
                    + "LegacyZen.script(" + ZenEmitter.str(v) + ", " + ZenEmitter.str(rel) + ", 0, null, [], function (Z) {\n"
                    + "  Z.unsupported(" + ZenEmitter.str("translation failed: " + e.getClass().getSimpleName()) + ", 0);\n"
                    + "});\n";
        }
        diagnostics.sort(Comparator.comparingInt(Diagnostic::line));
        return new Result(js, List.copyOf(diagnostics));
    }

    /** Statements in the file (nested ones and zenClass members included), for reports. */
    public static int countStatements(String source) {
        try {
            return ZenParser.parse(source == null ? "" : source.replace("\r\n", "\n"), new ArrayList<>()).statementCount();
        } catch (RuntimeException | StackOverflowError e) {
            return 0;
        }
    }
}
