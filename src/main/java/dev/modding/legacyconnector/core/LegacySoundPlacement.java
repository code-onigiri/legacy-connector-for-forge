package dev.modding.legacyconnector.core;

/**
 * Where a legacy sound without attenuation plays. In 1.12.2, 1.7.10 and older, {@code AttenuationType.NONE} only switched off the fall-off with
 * distance (paulscode's ATTENUATION_NONE: rolloff 0): the source stayed at its world position, so OpenAL still placed it left, right, ahead
 * or behind. Only the sounds made without a position (button clicks, music and records of the master record helpers: 0, 0, 0) play at the
 * listener. Read as "relative to the listener", a sound of an entity put the entity's world coordinates beside the listener's head: The
 * Betweenlands' Greebling music (NONE, at the Greebling, faded by the mod itself) played in one ear only, wherever the Greebling stood.
 */
public final class LegacySoundPlacement {
    private LegacySoundPlacement() {}

    /** Whether a legacy sound without attenuation at this position plays at the listener (it has no position of its own). */
    public static boolean atListener(double x, double y, double z) {
        return Math.abs(x) < 1.0E-3 && Math.abs(y) < 1.0E-3 && Math.abs(z) < 1.0E-3;
    }
}
