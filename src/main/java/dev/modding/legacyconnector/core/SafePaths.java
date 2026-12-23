package dev.modding.legacyconnector.core;

import java.io.File;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.util.regex.Pattern;

/**
 * Names from saved data, packs and mods turned into files below a folder. {@code /} and {@code \} both separate folders on every system. The loader has
 * the same rule for archives ({@code loader.ArchivePaths}, which this half cannot see); SafePathsTest compares the two.
 */
public final class SafePaths {
    private static final Pattern DRIVE = Pattern.compile("[A-Za-z]:.*", Pattern.DOTALL);

    private SafePaths() {}

    /** Whether a relative name has no root, drive or {@code ..} step (Windows drops trailing dots and spaces, so {@code ".. "} is one too). */
    public static boolean staysInside(String relative) {
        if (relative == null || relative.isBlank() || relative.indexOf('\0') >= 0 || DRIVE.matcher(relative).matches()) return false;
        if (relative.startsWith("/") || relative.startsWith("\\")) return false;
        for (String step : relative.split("[/\\\\]", -1)) {
            if (step.startsWith("..") && step.chars().allMatch(c -> c == '.' || c == ' ')) return false;
        }
        return true;
    }

    /** {@code folder/relative}, or null when it is not below {@code folder} (or cannot be a file here). */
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

    /**
     * {@link #inside(Path, String)} for the legacy API's {@link File}s: {@code new File(folder, relative)}, where a leading slash still means the folder.
     * Only the name decides, so what a system's file names allow stays as it was.
     */
    public static File inside(File folder, String relative) {
        return relative != null && staysInside(relative.replaceFirst("^[/\\\\]+", "")) ? new File(folder, relative) : null;
    }

    /** {@code folder/name} when that stays below the folder, else the name as one file of the folder with every unusual character replaced. */
    public static File insideOrFlat(File folder, String name) {
        File target = inside(folder, name);
        return target != null ? target : new File(folder, String.valueOf(name).replaceAll("[^A-Za-z0-9_.-]", "_"));
    }
}
