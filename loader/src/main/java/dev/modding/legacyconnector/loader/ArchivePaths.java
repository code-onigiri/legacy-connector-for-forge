package dev.modding.legacyconnector.loader;

import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.regex.Pattern;

/**
 * File names that come out of an archive, a manifest, a saved file or a mod's data, turned into places on disk. {@code /} and {@code \} both separate
 * folders on every system, so an archive gives the same result everywhere. The runtime half cannot see this
 * class: its {@code core.SafePaths} answers {@link #staysInside} the same way (SafePathsTest compares them).
 */
public final class ArchivePaths {
    /** Names Windows gives to devices, with or without an extension. */
    private static final Pattern RESERVED = Pattern.compile("(?i)(con|prn|aux|nul|conin\\$|conout\\$|(com|lpt)[0-9\u00b9\u00b2\u00b3])[ ]*([.].*)?");
    private static final Pattern DRIVE = Pattern.compile("[A-Za-z]:.*", Pattern.DOTALL);

    private ArchivePaths() {}

    /**
     * The plain file name of an archive's entry name ({@code libs/x.jar} gives {@code x.jar}), or null when the name cannot be one: empty or a folder,
     * a {@code ..} step anywhere, a {@code :}, control characters, a Windows device name, a trailing dot or space.
     */
    public static String plainName(String entryName) {
        if (entryName == null || entryName.indexOf(':') >= 0 || entryName.chars().anyMatch(Character::isISOControl)) return null;
        String name = "";
        for (String step : entryName.split("[/\\\\]", -1)) {
            if (climbs(step)) return null;
            name = step;
        }
        if (name.isBlank() || name.endsWith(".") || name.endsWith(" ") || RESERVED.matcher(name).matches()) return null;
        return name;
    }

    /** {@link #plainName} of an entry that has to be an archive itself ({@code .jar} or {@code .zip}), else null. */
    public static String plainArchiveName(String entryName) {
        String name = plainName(entryName);
        if (name == null) return null;
        String lower = name.toLowerCase(Locale.ROOT);
        return lower.length() > 4 && (lower.endsWith(".jar") || lower.endsWith(".zip")) ? name : null;
    }

    /** {@code folder/fileName}, or null when that is not a file directly in {@code folder} (or cannot be a file on this system). */
    public static Path child(Path folder, String fileName) {
        if (fileName == null || fileName.indexOf('/') >= 0 || fileName.indexOf('\\') >= 0 || !staysInside(fileName)) return null;
        try {
            Path base = folder.toAbsolutePath().normalize();
            Path target = base.resolve(fileName).normalize();
            return base.equals(target.getParent()) ? folder.resolve(fileName) : null;
        } catch (InvalidPathException e) {
            return null; // a character this system's file names cannot hold
        }
    }

    /** {@code folder/relative} for a name that may have folders in it, or null when it is not below {@code folder} (or cannot be a file here). */
    public static Path inside(Path folder, String relative) {
        if (!staysInside(relative)) return null;
        try {
            Path base = folder.toAbsolutePath().normalize();
            Path target = base.resolve(relative).normalize();
            return !target.equals(base) && target.startsWith(base) ? folder.resolve(relative) : null;
        } catch (InvalidPathException e) {
            return null;
        }
    }

    /** A path for the log, with the user's home folder shown as {@code ~}. */
    public static String shown(Path path) {
        if (path == null) return "null";
        String home = System.getProperty("user.home", "");
        if (home.isBlank()) return path.toString();
        try {
            Path base = Path.of(home).toAbsolutePath().normalize(), full = path.toAbsolutePath().normalize();
            return !full.equals(base) && full.startsWith(base) ? "~" + java.io.File.separator + base.relativize(full) : path.toString();
        } catch (InvalidPathException e) {
            return path.toString();
        }
    }

    /** Whether a relative name has no root, drive or {@code ..} step (Windows drops trailing dots and spaces, so {@code ".. "} is one too). */
    public static boolean staysInside(String relative) {
        if (relative == null || relative.isBlank() || relative.indexOf('\0') >= 0 || DRIVE.matcher(relative).matches()) return false;
        if (relative.startsWith("/") || relative.startsWith("\\")) return false;
        for (String step : relative.split("[/\\\\]", -1)) if (climbs(step)) return false;
        return true;
    }

    private static boolean climbs(String step) {
        return step.startsWith("..") && step.chars().allMatch(c -> c == '.' || c == ' ');
    }

    /** A name for the log: control characters replaced, cut to a readable length. */
    static String shown(String name) {
        String s = String.valueOf(name).replaceAll("\\p{Cntrl}", "?");
        return s.length() > 160 ? s.substring(0, 160) + "..." : s;
    }
}
