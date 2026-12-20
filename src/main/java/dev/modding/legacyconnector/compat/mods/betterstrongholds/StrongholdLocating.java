package dev.modding.legacyconnector.compat.mods.betterstrongholds;

import java.nio.charset.StandardCharsets;
import net.minecraft.server.packs.PackType;
import dev.modding.legacyconnector.core.pack.GeneratedPack;

/**
 * Mod-specific (1.16 Better Strongholds, loss row 101), removable. The mod's 1.16 mixins replace the game's stronghold with its own: one cancels
 * {@code ChunkGenerator.generateStrongholds} (no vanilla ring), one makes {@code /locate stronghold} answer with an error, one sends the eye of ender to
 * the mod's stronghold. The first two targets are gone in 1.21.1 (the ring lives in {@code ChunkGeneratorStructureState}, locate takes structure
 * holders), so the same result is given the way a 1.21.1 mod gives it, as data: the mod's stronghold joins {@code #minecraft:eye_of_ender_located}, and
 * the game's stronghold has no biomes (its biome tag is emptied), so none generates and the eye and {@code /locate} find only the mod's.
 */
public final class StrongholdLocating {
    static final String MOD = "betterstrongholds";
    static final String STRUCTURE = MOD + ":stronghold";
    static final String EYE_TAG = "data/minecraft/tags/worldgen/structure/eye_of_ender_located.json";
    /** The mod's stronghold as the layer's structure bridge writes it (a structure registered in code; an earlier contributor of this pack). */
    static final String STRUCTURE_FILE = "data/" + MOD + "/worldgen/structure/stronghold.json";
    private static final java.util.concurrent.atomic.AtomicBoolean WARNED = new java.util.concurrent.atomic.AtomicBoolean();
    static final String VANILLA_BIOMES = "data/minecraft/tags/worldgen/biome/has_structure/stronghold.json";

    private StrongholdLocating() {}

    public static void install() {
        // asked when the data pack is built (hosted mods are listed by then); late, so the emptied tag replaces what the biome bridges wrote
        // (the mod's 1.16 mixin removed the game's stronghold in every biome, a hosted mod's included)
        GeneratedPack.addLateContributor((type, out) -> contribute(type, net.minecraftforge.fml.ModList.get().isLoaded(MOD), out));
    }

    /** The two tag files, only for server data, with the mod loaded and its stronghold written by the structure bridge; otherwise nothing is written and the game keeps its strongholds. */
    static void contribute(PackType type, boolean loaded, java.util.Map<String, java.util.function.Supplier<byte[]>> out) {
        if (type != PackType.SERVER_DATA || !loaded) return;
        if (!out.containsKey(STRUCTURE_FILE)) {
            // the game's stronghold stays: with neither, a world would have no stronghold and no way to the End
            if (WARNED.compareAndSet(false, true)) org.slf4j.LoggerFactory.getLogger("LegacyConnector/compat").warn(
                    "{} is loaded but its stronghold structure was not registered; the game's strongholds are kept", MOD);
            return;
        }
        byte[] eye = ("{\"replace\":false,\"values\":[{\"id\":\"" + STRUCTURE + "\",\"required\":false}]}").getBytes(StandardCharsets.UTF_8);
        out.put(EYE_TAG, () -> eye);
        byte[] none = "{\"replace\":true,\"values\":[]}".getBytes(StandardCharsets.UTF_8);
        out.remove(VANILLA_BIOMES); // the pack unites tag files written twice: drop what the biome bridges wrote, then write it empty
        out.put(VANILLA_BIOMES, () -> none);
    }
}
