package dev.modding.legacyconnector.v1_7_10.bridge;

import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.world.level.LevelAccessor;

/**
 * Legacy music discs helper (1.20.1 uses RecordItem + SoundEvent directly instead of 1.21 JukeboxSong registry).
 */
public final class Records1710 {
    private Records1710() {}

    /** The registry id of the song of a legacy disc item id, or -1 on 1.20.1. */
    public static int songId(LevelAccessor level, int legacyItemId) {
        return -1;
    }

    /** Data pack contributor: no-op on 1.20.1 (no jukebox_song registry). */
    public static void contribute(Map<String, Supplier<byte[]>> out) {
    }
}
