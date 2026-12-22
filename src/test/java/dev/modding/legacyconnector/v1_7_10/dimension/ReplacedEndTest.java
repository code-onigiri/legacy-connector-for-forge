package dev.modding.legacyconnector.v1_7_10.dimension;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import net.minecraft.world.level.dimension.DimensionType;
import org.junit.jupiter.api.Test;

class ReplacedEndTest {
    // an unreadable type fails the registry load, which crashes the game on opening the singleplayer screen
    @Test
    void replacedEndsDimensionTypeIsWrittenAsTheGamesOwn() throws Exception {
        try (var in = DimensionType.class.getResourceAsStream("/data/minecraft/dimension_type/the_end.json")) {
            var vanilla = JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8));

            assertEquals(vanilla, JsonParser.parseString(ReplacedEnd.TYPE_JSON));
        }
    }
}
