package dev.modding.legacyconnector.v1_7_10.bridge;

import java.nio.charset.StandardCharsets;
import java.util.UUID;

/** Helpers that translated Minecraft 1.7.2 jars call (the loader's {@code Mc172Calls} rewrites the calls, see {@code docs/wiki/Legacy-1.7.2.md}). */
public final class Compat172 {
    private Compat172() {}

    /**
     * Minecraft 1.7.2's {@code new GameProfile(String id, String name)} took the id as a string; 1.7.6 changed authlib to {@code UUID}. A UUID string (with or
     * without dashes) is that UUID; an empty or missing one is the offline UUID of the name, as the game derives it.
     */
    public static UUID profileId(String id, String name) {
        if (id != null) {
            String s = id.trim();
            try {
                if (s.length() == 32) s = s.substring(0, 8) + "-" + s.substring(8, 12) + "-" + s.substring(12, 16) + "-" + s.substring(16, 20) + "-" + s.substring(20);
                if (s.length() == 36) return UUID.fromString(s);
            } catch (IllegalArgumentException e) {
                // not a UUID: falls through to the offline id
            }
        }
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
    }
}
