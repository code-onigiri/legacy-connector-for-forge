package dev.modding.legacyconnector.core.glsl;

import java.util.function.Supplier;

/**
 * The GL fog parameters a translated program reads as {@code gl_Fog} ({@code lc_Fog}: start, end, density, scale; the colour is the shader fog colour).
 * The core profile keeps no fog state, so each version layer that keeps GL's fog parameters registers where they are: one source for the programs of
 * 1.16+ mods (made through the game's program classes, drawn through {@code BufferUploader}), one for the programs of older mods (GL calls). A parameter
 * a source does not know (NaN), or a missing source, falls back to the shader fog's linear range and GL's default density 1.
 */
public final class LegacyGlFog {
    private LegacyGlFog() {}

    /** GL fog parameters; NaN = not known. */
    public record Params(float start, float end, float density) {}

    private static volatile Supplier<Params> uploaderSource, callSource;

    /** Registers the source of {@code uploaderPrograms} (true: 1.16+ mods' programs; false: older mods' programs). */
    public static void source(boolean uploaderPrograms, Supplier<Params> source) {
        if (uploaderPrograms) uploaderSource = source;
        else callSource = source;
    }

    /** The parameters for a program of the kind {@code uploaderPrograms}; {@code frameStart}/{@code frameEnd}: the shader fog's linear range. */
    public static Params of(boolean uploaderPrograms, float frameStart, float frameEnd) {
        Supplier<Params> source = uploaderPrograms ? uploaderSource : callSource;
        Params p = null;
        if (source != null) {
            try {
                p = source.get();
            } catch (RuntimeException | LinkageError e) {
                p = null; // a layer's state that cannot be read: the shader fog stands
            }
        }
        if (p == null) return new Params(frameStart, frameEnd, 1.0F);
        return new Params(Float.isNaN(p.start()) ? frameStart : p.start(), Float.isNaN(p.end()) ? frameEnd : p.end(), Float.isNaN(p.density()) ? 1.0F : p.density());
    }
}
