package dev.modding.legacyconnector.core.pack;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.server.packs.PackType;

/** Version-independent generated data: the world generation hook that runs legacy chunk decorators, legacy fishing loot. */
public final class CoreData implements GeneratedPack.Contributor {
    @Override
    public void contribute(PackType type, Map<String, Supplier<byte[]>> out) {
        if (type != PackType.SERVER_DATA) return;
        put(out, "data/legacyconnector/worldgen/configured_feature/legacy_worldgen.json", "{\"type\":\"legacyconnector:legacy_worldgen\",\"config\":{}}");
        put(out, "data/legacyconnector/worldgen/placed_feature/legacy_worldgen.json", "{\"feature\":\"legacyconnector:legacy_worldgen\",\"placement\":[]}");
        put(out, "data/legacyconnector/worldgen/configured_feature/legacy_biome.json", "{\"type\":\"legacyconnector:legacy_biome\",\"config\":{}}");
        put(out, "data/legacyconnector/worldgen/placed_feature/legacy_biome.json", "{\"feature\":\"legacyconnector:legacy_biome\",\"placement\":[]}");
        // what 1.7.10 mods added to fishing (FishingHooks)
        put(out, "data/legacyconnector/loot_modifiers/legacy_fishing.json", dev.modding.legacyconnector.v1_7_10.bridge.LegacyFishingLoot.MODIFIER_JSON);
        // legacy emulation mode (ores dropping themselves, no vanilla copper in loot); does nothing while the mode is off
        put(out, "data/legacyconnector/loot_modifiers/legacy_emulation.json", dev.modding.legacyconnector.core.emulation.LegacyEmulationLoot.MODIFIER_JSON);
        // what 1.7.10 coremods did to dungeon and structure chests after the game filled them; does nothing without such hooks
        put(out, "data/legacyconnector/loot_modifiers/coremod_chest_hooks.json", dev.modding.legacyconnector.v1_7_10.bridge.CoremodChestLoot.MODIFIER_JSON);
        put(out, "data/forge/loot_modifiers/global_loot_modifiers.json",
                "{\"replace\":false,\"entries\":[\"legacyconnector:legacy_fishing\",\"legacyconnector:legacy_emulation\",\"legacyconnector:coremod_chest_hooks\"]}");
        // one placed feature per legacy world generator and the biome modifier that adds them (and legacy_worldgen) in legacy order
        dev.modding.legacyconnector.core.worldgen.LegacyGenerators.contribute(out);
    }

    private static void put(Map<String, Supplier<byte[]>> out, String path, String json) {
        byte[] bytes = json.getBytes(StandardCharsets.UTF_8);
        out.put(path, () -> bytes);
    }

    @Override
    public String toString() {
        return "core";
    }
}
