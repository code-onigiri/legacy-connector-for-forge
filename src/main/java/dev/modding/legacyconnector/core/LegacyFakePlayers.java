package dev.modding.legacyconnector.core;

import com.mojang.authlib.GameProfile;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.common.util.FakePlayer;

/**
 * The fake players legacy mods ask for ({@code FakePlayerFactory.get}, {@code new FakePlayer(world, profile)}), one per level and profile.
 *
 * <p>Vanilla's {@code ServerPlayer} constructor places a new player near the world spawn and, in a world with a sky, searches that area for
 * a free spot, loading the chunks there and waiting for them. Legacy mods make fake players during world generation (an NPC whose farming
 * AI keeps one, spawned by a structure): there the wait blocks a generation worker on chunks that need the other workers, which may be
 * waiting for a lock the first one holds, and the server stops for good. A fake player is never seen and needs no spot, so this one stays
 * at the spawn position as given and touches no chunk.</p>
 */
public final class LegacyFakePlayers {
    private LegacyFakePlayers() {}

    /** Per level; a level's entry goes when it unloads (its fake players hold it). */
    private static final Map<ServerLevel, Map<GameProfile, FakePlayer>> PLAYERS = new HashMap<>();

    static {
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.addListener((net.minecraftforge.event.level.LevelEvent.Unload e) -> {
            if (e.getLevel() instanceof ServerLevel level) unload(level);
        });
    }

    /** Forgets the fake players of a level. */
    public static void unload(ServerLevel level) {
        synchronized (PLAYERS) {
            PLAYERS.remove(level);
        }
    }

    /** The fake player of {@code profile} in {@code level}, made on first use without loading a chunk. */
    public static FakePlayer get(ServerLevel level, GameProfile profile) {
        synchronized (PLAYERS) {
            return PLAYERS.computeIfAbsent(level, l -> new HashMap<>()).computeIfAbsent(profile, p -> new Placed(level, p));
        }
    }

    /** A fake player that keeps the spawn position as given (no spot search, so no chunk loads). */
    static final class Placed extends FakePlayer {
        Placed(ServerLevel level, GameProfile profile) {
            super(level, profile);
        }
    }
}
