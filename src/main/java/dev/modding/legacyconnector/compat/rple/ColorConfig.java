package dev.modding.legacyconnector.compat.rple;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.util.HashMap;
import java.util.Map;

/**
 * Reads the color files a user wrote (or had written) for 1.7.10's RPLE, {@code config/rple/*.json}: a {@code palette} of named colors and
 * the maps {@code brightness} and {@code translucency} from block ids to a palette name or a hex color {@code 0xRGB}.
 */
final class ColorConfig {
    private static final String GREY = "light_value:";

    private ColorConfig() {}

    /**
     * @param dump the file is RPLE's own dump: its {@code light_value:N} entries of vanilla blocks only repeat the uncolored vanilla light
     *             levels and are no color choice
     * @throws RuntimeException the file is not a JSON object
     */
    static BlockColors.Table parse(String json, boolean dump) {
        JsonObject root = JsonParser.parseString(json).getAsJsonObject();
        BlockColors.Table out = new BlockColors.Table();
        Map<String, Integer> palette = new HashMap<>();
        for (var e : object(root, "palette").entrySet()) {
            int color = hex(string(e.getValue()));
            if (color == BlockColors.NONE) out.unreadable++;
            else palette.put(e.getKey(), color);
        }
        read(object(root, "brightness"), palette, dump, out, out.brightness);
        read(object(root, "translucency"), palette, dump, out, out.translucency);
        return out;
    }

    private static void read(JsonObject from, Map<String, Integer> palette, boolean dump, BlockColors.Table out, Map<String, BlockColors> to) {
        for (var e : from.entrySet()) {
            BlockColors.BlockId id = BlockColors.BlockId.parse(e.getKey());
            String value = string(e.getValue());
            if (dump && id != null && value != null && value.startsWith(GREY) && id.name().startsWith("minecraft:")) continue;
            int color = color(value, palette);
            if (id == null || color == BlockColors.NONE) out.unreadable++;
            else BlockColors.Table.set(to, id, color);
        }
    }

    private static int color(String value, Map<String, Integer> palette) {
        if (value == null) return BlockColors.NONE;
        Integer named = palette.get(value);
        if (named != null) return named;
        if (value.startsWith(GREY)) { // known without a palette
            try {
                return grey(Integer.parseInt(value.substring(GREY.length())));
            } catch (NumberFormatException ex) {
                return BlockColors.NONE;
            }
        }
        return hex(value);
    }

    /** The uncolored light of a vanilla level, or {@link BlockColors#NONE}. */
    static int grey(int level) {
        return level < 0 || level > 15 ? BlockColors.NONE : level * 0x111;
    }

    private static int hex(String value) {
        return value != null && value.matches("0x[0-9A-Fa-f]{3}") ? Integer.parseInt(value.substring(2), 16) : BlockColors.NONE;
    }

    private static JsonObject object(JsonObject root, String key) {
        JsonElement e = root.get(key);
        return e != null && e.isJsonObject() ? e.getAsJsonObject() : new JsonObject();
    }

    private static String string(JsonElement e) {
        return e != null && e.isJsonPrimitive() ? e.getAsString() : null;
    }
}
