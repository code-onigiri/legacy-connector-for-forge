package dev.modding.legacyconnector.core;

import dev.modding.legacyconnector.util.LegacyCallers;

/**
 * Whether the game a mod was written for took a rider off a living mount when its head went under water. Minecraft 1.6 began with it (read from the class
 * files: {@code EntityLivingBase.onEntityUpdate} of 1.6.4 has the check, the same method of 1.0, 1.1, 1.2.5, 1.3.2, 1.4.7 and 1.5.2 has none, and nothing else
 * in those games does it). A mod hosted on a later version's shim keeps the rule of its own game.
 */
public final class WaterMounts {
    private static final ClassValue<Boolean> LETS_GO = new ClassValue<>() {
        @Override
        protected Boolean computeValue(Class<?> type) {
            return letsGo(LegacyCallers.writtenFor(type));
        }
    };

    private WaterMounts() {}

    /** The rule of the version the living mount's class was written for. */
    public static boolean letsGo(Class<?> mount) {
        return LETS_GO.get(mount);
    }

    /** The empty string is a class of no translated jar: the shim's own rule, 1.7.10's. */
    static boolean letsGo(String version) {
        String[] v = version.split("[^0-9]+");
        if (v.length < 2 || !v[0].equals("1") || v[1].isEmpty()) return true;
        return Integer.parseInt(v[1]) >= 6;
    }
}
