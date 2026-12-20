package dev.modding.legacyconnector.compat.terrablender;

/**
 * TerraBlender surface rules hook (1.16.5 layer is omitted in the 1.20.1 Forge port).
 */
public final class LegacySurfaceRules {
    private LegacySurfaceRules() {
    }

    /** From common setup (no-op without 1.16.5 layer). */
    public static synchronized void register() {
    }
}
