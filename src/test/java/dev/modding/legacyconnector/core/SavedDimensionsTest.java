package dev.modding.legacyconnector.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.JsonOps;
import java.util.Set;
import org.junit.jupiter.api.Test;

public class SavedDimensionsTest {
    // a world saved while Galacticraft's asteroids biome was registered
    @Test
    void biomesOfLegacyModsThatAreGoneAreLeftOut() {
        var settings = JsonParser.parseString("""
                {"dimensions": {
                  "minecraft:overworld": {"generator": {"biome_source": {"preset": "minecraft:overworld"}}},
                  "witchery:torment": {"generator": {"biome_source": {"dimension": 56,
                    "biomes": ["minecraft:plains", "galacticraftmars:asteroids", "galacticraftmars:mars", "othermod:gone"]}}},
                  "witchery:mirror": {"generator": {"biome_source": {"biomes": "#galacticraftmars:gone"}}}}}""");
        var result = (JsonObject) SavedDimensions.withoutBiomes(new Dynamic<>(JsonOps.INSTANCE, settings), Set.of("galacticraftmars", "witchery"),
                biome -> biome.getPath().equals("mars")).getValue();

        var expected = JsonParser.parseString(settings.toString().replace("\"galacticraftmars:asteroids\",", ""));
        assertEquals(expected, result);
    }

    // a world saved while GregTech's dimension was called kubatech:mod
    @Test
    void onlyLegacyDimensionsWithoutATypeAreLeftOut() {
        var settings = JsonParser.parseString("""
                {"seed": 1, "dimensions": {
                  "minecraft:overworld": {"type": "minecraft:overworld"},
                  "kubatech:mod": {"type": "kubatech:mod"},
                  "witchery:torment": {"type": "witchery:torment"},
                  "othermod:place": {"type": "othermod:gone"}}}""");
        var result = (JsonObject) SavedDimensions.without(new Dynamic<>(JsonOps.INSTANCE, settings), Set.of("kubatech", "witchery"),
                type -> type.getNamespace().equals("minecraft") || type.toString().equals("witchery:torment")).getValue();

        assertEquals(Set.of("minecraft:overworld", "witchery:torment", "othermod:place"), result.getAsJsonObject("dimensions").keySet());
        assertEquals(1, result.get("seed").getAsInt());
    }
}
