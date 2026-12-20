package dev.modding.legacyconnector.v1_7_10.client;

/**
 * Fog parameters legacy fog handlers set with {@code GL11.glFogf}/{@code glFogi} (Biomes O' Plenty's biome fog, planet
 * fog). The modern game has no fixed-function fog: what a handler sets while its fog event runs is captured here and
 * applied to the modern fog of the frame; fog calls at other times change nothing.
 */
public final class LegacyFog {
    public static final int GL_FOG_DENSITY = 0x0B62;
    public static final int GL_FOG_START = 0x0B63;
    public static final int GL_FOG_END = 0x0B64;
    public static final int GL_FOG_MODE = 0x0B65;
    public static final int GL_EXP = 0x0800;
    public static final int GL_EXP2 = 0x0801;
    public static final int GL_FOG_COLOR = 0x0B66;

    private static boolean capturing;
    public static float start;
    public static float end;
    public static float density;
    public static int mode;

    /**
     * Fog a sky renderer set with GL calls itself during the current sky pass (outside a fog event): 1.7.10/1.12 GL kept it for the
     * pass's later fogged draws. The Betweenlands' rift draws the overworld sky into its own buffer under the overworld's fog colour;
     * the frame's fog (the dimension's) turned that sky gray. Cleared when a sky pass begins, so it never outlives the renderer that set it.
     */
    public record SkyFog(float r, float g, float b, float a, float start, float end) {}

    private static float[] skyColor;
    private static float skyStart = Float.NaN;
    private static float skyEnd = Float.NaN;
    private static float skyDensity = Float.NaN;
    private static int skyMode = -1;

    /**
     * Fog legacy code set with GL calls itself outside a fog event, for the world geometry it draws after (see LegacyFixedFunction): mode
     * (fog modes of legacy_ff.fsh: 3 linear, 4 exp, 5 exp2), colour, start, end, density; NaN where it set none (the frame's value then).
     * Quantized: one render type per look. Lives until the outermost legacy render context ends ({@link #resetWorld}): 1.7.10's
     * renderer set its own fog again before the next pass.
     */
    public record WorldFog(int mode, float r, float g, float b, float start, float end, float density) {}

    private static float[] worldColor;
    private static float worldStart = Float.NaN;
    private static float worldEnd = Float.NaN;
    private static float worldDensity = Float.NaN;
    private static int worldMode = -1;

    public static void resetWorld() {
        worldColor = null;
        worldStart = worldEnd = worldDensity = Float.NaN;
        worldMode = -1;
    }

    /** The fog legacy code set for its own world geometry, or null when it set none (the frame's fog applies). */
    public static WorldFog worldFog() {
        float[] c = worldColor;
        if (c == null && worldMode < 0 && Float.isNaN(worldStart) && Float.isNaN(worldEnd) && Float.isNaN(worldDensity)) return null;
        int mode = worldMode == GL_EXP ? 4 : worldMode == GL_EXP2 ? 5 : 3;
        return new WorldFog(mode, c == null ? Float.NaN : q(c[0]), c == null ? Float.NaN : q(c[1]), c == null ? Float.NaN : q(c[2]),
                Float.isNaN(worldStart) ? Float.NaN : Math.round(worldStart * 4.0F) / 4.0F,
                Float.isNaN(worldEnd) ? Float.NaN : Math.round(worldEnd * 4.0F) / 4.0F,
                Float.isNaN(worldDensity) ? Float.NaN : Math.round(worldDensity * 100000.0F) / 100000.0F);
    }

    public static void beginSkyPass() {
        skyColor = null;
        skyStart = skyEnd = skyDensity = Float.NaN;
        skyMode = -1;
    }

    /** Called by the GL11 emulation for {@code glFog(GL_FOG_COLOR, ...)}. */
    public static void color(int pname, java.nio.FloatBuffer params) {
        if (pname != GL_FOG_COLOR || params == null || params.remaining() < 4 || capturing
                || !com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread()) return;
        int p = params.position();
        skyColor = new float[] {params.get(p), params.get(p + 1), params.get(p + 2), params.get(p + 3)};
        worldColor = skyColor;
    }

    /** The fog a sky renderer set during this pass, or null when it set none (the frame's fog applies). Quantized: one render type per look. */
    public static SkyFog skyFog() {
        float[] c = skyColor;
        if (c == null && Float.isNaN(skyStart) && Float.isNaN(skyEnd) && Float.isNaN(skyDensity)) return null;
        float[] frame = com.mojang.blaze3d.systems.RenderSystem.getShaderFogColor();
        if (c == null) c = frame;
        float start = skyStart, end = skyEnd;
        if ((skyMode == GL_EXP || skyMode == GL_EXP2) && !Float.isNaN(skyDensity)) {
            start = 0.0F;
            end = skyDensity <= 0.0F ? Float.MAX_VALUE : (skyMode == GL_EXP2 ? 2.0F : 3.0F) / skyDensity;
        }
        if (Float.isNaN(start)) start = com.mojang.blaze3d.systems.RenderSystem.getShaderFogStart();
        if (Float.isNaN(end)) end = com.mojang.blaze3d.systems.RenderSystem.getShaderFogEnd();
        return new SkyFog(q(c[0]), q(c[1]), q(c[2]), q(c[3]), Math.round(start * 2.0F) / 2.0F, Math.round(end * 2.0F) / 2.0F);
    }

    private static float q(float v) {
        return Math.round(Math.max(0.0F, Math.min(1.0F, v)) * 255.0F) / 255.0F;
    }

    private LegacyFog() {}

    public static void begin() {
        capturing = true;
        start = Float.NaN;
        end = Float.NaN;
        density = Float.NaN;
        mode = -1;
    }

    public static void end() {
        capturing = false;
    }

    /** Called by the GL11 emulation for {@code glFogf} and {@code glFogi}. */
    public static void fog(int pname, float value) {
        if (!com.mojang.blaze3d.systems.RenderSystem.isOnRenderThread()) return;
        if (!capturing) {
            switch (pname) {
                case GL_FOG_START -> skyStart = worldStart = value;
                case GL_FOG_END -> skyEnd = worldEnd = value;
                case GL_FOG_DENSITY -> skyDensity = worldDensity = value;
                case GL_FOG_MODE -> skyMode = worldMode = (int) value;
                default -> {
                }
            }
            return;
        }
        switch (pname) {
            case GL_FOG_START -> start = value;
            case GL_FOG_END -> end = value;
            case GL_FOG_DENSITY -> density = value;
            case GL_FOG_MODE -> mode = (int) value;
            default -> {
            }
        }
    }

    /** Linear fog that looks like exponential fog of the density: it is nearly opaque at 3 / density. */
    public static float expEnd(float density) {
        return density <= 0.0F ? Float.MAX_VALUE : (mode == GL_EXP2 ? 2.0F : 3.0F) / density;
    }
}
