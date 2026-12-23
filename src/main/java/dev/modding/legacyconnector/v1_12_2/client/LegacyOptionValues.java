package dev.modding.legacyconnector.v1_12_2.client;

/**
 * 1.12 option fields whose values the modern options do not take as they are. The modern {@code OptionInstance.set} logs an error for a value out
 * of its range and puts the option back to its DEFAULT, so a fullbright mod writing {@code gammaSetting = 100} every tick logged every tick and
 * reset the player's brightness to 50 %; such values are clamped to the modern range. 1.12's {@code fancyGraphics} is a boolean while the modern
 * mode also has Fabulous: a mod saving and restoring the field must not leave a Fabulous player on Fancy.
 */
public final class LegacyOptionValues {
    /** Graphics mode ids of the modern {@code GraphicsStatus}. */
    public static final int FAST = 0, FANCY = 1;

    /** The non-fast mode a legacy write of {@code fancyGraphics = false} replaced, restored by the next {@code true}. */
    private static int lastFancy = FANCY;

    private LegacyOptionValues() {}

    /** The modern graphics mode id for a legacy write of {@code fancyGraphics} while the mode is {@code current}. */
    public static int graphicsMode(boolean fancy, int current) {
        if (!fancy) {
            if (current != FAST) lastFancy = current;
            return FAST;
        }
        return current != FAST ? current : lastFancy;
    }

    /** The modern gamma (0 to 1) for a legacy {@code gammaSetting}. */
    public static double gamma(float v) {
        return v >= 1.0F ? 1.0 : v > 0.0F ? v : 0.0;
    }

    /** The modern field of view (30 to 110) for a legacy {@code fovSetting}. */
    public static int fov(float v) {
        return Math.max(30, Math.min(110, (int) v));
    }

    /** Tests only. */
    static void reset() {
        lastFancy = FANCY;
    }
}
