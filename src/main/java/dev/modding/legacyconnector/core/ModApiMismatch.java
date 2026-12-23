package dev.modding.legacyconnector.core;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Recognises a linkage error that comes from two legacy mods whose versions do not fit: code of one mod uses a class, method or field of
 * another <em>installed</em> mod that this version of it does not have. The layer has no part in it (the same jars fail the same way under
 * Forge), so neither the message nor the consequences should be those of a missing layer API.
 *
 * <p>The code that fails is not always the mod whose step runs: a mod that calls the plugins other mods register with it runs their code
 * inside its own init. The stack trace tells whose code it was.</p>
 */
public final class ModApiMismatch {
    /** {@code user}'s code needs {@code missing} (a class name), which the installed {@code provider} does not have (or not in that shape). */
    public record Clash(String missing, LegacyModRecord user, LegacyModRecord provider) {
        /** For players and the log: "A was made for another version of B (B 2.0 is installed)". */
        public String sentence() {
            return user.legacyId + " was made for another version of " + provider.legacyId + " (" + provider.legacyId + " " + installed(provider) + " is installed)";
        }

        private static String installed(LegacyModRecord mod) {
            try {
                return mod.modVersion();
            } catch (RuntimeException e) {
                return "in this version"; // no metadata and no container
            }
        }
    }

    /** What the search needs to know of one mod: its module, that module's packages and the package of its main class ("" when unknown). */
    record Side(LegacyModRecord mod, String module, Set<String> packages, String mainPackage) {
        static Side of(LegacyModRecord mod) {
            if (mod.mainClass == null) return new Side(mod, null, Set.of(), "");
            Module module = mod.mainClass.getModule();
            return new Side(mod, module.getName(), module.isNamed() ? module.getPackages() : Set.of(), mod.mainClass.getPackageName());
        }
    }

    private static final Pattern CLASS_NAME = Pattern.compile("[\\w$]+(?:[./][\\w$]+)+");
    /** The JVM's texts: {@code Class a.B does not have member field 'int c'} and {@code 'java.util.Map a.B.c(int)'}. */
    private static final Pattern MEMBER_OWNER = Pattern.compile("Class ([\\w.$]+) does not have member|'[\\w.$\\[\\]]+ ([\\w.$]+)\\.[\\w$<>]+\\(");

    private ModApiMismatch() {}

    /** The clash behind {@code t}, thrown while a step of {@code running} ran, or null when it is anything else. */
    public static Clash find(LegacyModRecord running, Throwable t, Collection<LegacyModRecord> mods) {
        List<Side> sides = new ArrayList<>();
        for (LegacyModRecord m : mods) sides.add(Side.of(m));
        return find(Side.of(running), t, sides);
    }

    static Clash find(Side running, Throwable t, List<Side> sides) {
        LinkageError error = linkageError(t);
        String missing = error == null ? null : missingClass(error);
        if (missing == null) return null;
        Side provider = provider(missing, sides);
        if (provider == null) return null;
        Side user = running;
        frames:
        for (StackTraceElement frame : error.getStackTrace()) {
            if (frame.getModuleName() == null) continue;
            if (frame.getModuleName().equals(running.module)) break;
            for (Side s : sides) {
                if (!frame.getModuleName().equals(s.module)) continue;
                user = s;
                break frames;
            }
        }
        if (user.module == null || user.module.equals(provider.module)) return null; // a mod that lacks a class of its own
        return new Clash(missing, user.mod, provider.mod);
    }

    /** The missing-class or missing-member error at the bottom of the cause chain (below it only the class loader's ClassNotFoundException), or null. */
    private static LinkageError linkageError(Throwable t) {
        Throwable c = t;
        for (int i = 0; i < 12 && c != null; i++, c = c.getCause()) {
            if (!(c instanceof NoSuchMethodError || c instanceof NoSuchFieldError || c instanceof NoClassDefFoundError)) continue;
            if (c.getCause() == null || c.getCause() instanceof ClassNotFoundException) return (LinkageError) c;
        }
        return null;
    }

    private static String missingClass(LinkageError e) {
        String message = e.getMessage();
        if (message == null) return null;
        // "Could not initialize class X" and "X (wrong name: Y)" are no missing classes: only a bare name is
        if (e instanceof NoClassDefFoundError) return CLASS_NAME.matcher(message).matches() ? message.replace('/', '.') : null;
        Matcher m = MEMBER_OWNER.matcher(message);
        if (!m.find()) return null;
        return m.group(1) != null ? m.group(1) : m.group(2);
    }

    /** The mod whose module has the class's package; for a package that is gone too, the mod whose main class's package it lies under. */
    private static Side provider(String className, List<Side> sides) {
        String pkg = className.substring(0, Math.max(0, className.lastIndexOf('.')));
        for (Side s : sides) if (s.module != null && s.packages.contains(pkg)) return s;
        Side best = null;
        for (Side s : sides) {
            if (s.module == null || s.mainPackage.indexOf('.') < 0 || !pkg.startsWith(s.mainPackage + ".")) continue;
            if (best == null || s.mainPackage.length() > best.mainPackage.length()) best = s;
        }
        return best;
    }
}
