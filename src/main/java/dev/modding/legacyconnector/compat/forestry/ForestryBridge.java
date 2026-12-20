package dev.modding.legacyconnector.compat.forestry;

/**
 * Stub for optional Forestry CE bridge on Forge 1.20.1.
 * Legacy Forestry 4.x mods run directly through the 1.7.10 shim when installed.
 */
public final class ForestryBridge {
    private ForestryBridge() {}

    public static boolean active() {
        return false;
    }

    public static void install() {
    }
}
