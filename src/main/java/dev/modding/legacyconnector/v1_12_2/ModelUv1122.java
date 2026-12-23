package dev.modding.legacyconnector.v1_12_2;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;

/**
 * Faces of a mod's block model that read past their texture ({@code "uv": [0, 0, 1, 18]} on a leg 18 pixels long, or a face without a uv on an
 * element that leaves the block, whose uv is its position). The texels past the edge are whatever texture lies beside it in the atlas, which is
 * another one in every game: such a face reads up to the edge of its own texture.
 */
final class ModelUv1122 {
    private ModelUv1122() {}

    /** Brings every face's uv into the texture; whether the model changed. */
    static boolean contain(JsonObject model) {
        if (!model.has("elements") || !model.get("elements").isJsonArray()) return false;
        boolean changed = false;
        for (JsonElement e : model.getAsJsonArray("elements")) {
            if (!e.isJsonObject() || !e.getAsJsonObject().has("faces") || !e.getAsJsonObject().get("faces").isJsonObject()) continue;
            JsonObject element = e.getAsJsonObject();
            for (var face : element.getAsJsonObject("faces").entrySet()) {
                if (!face.getValue().isJsonObject()) continue;
                JsonObject json = face.getValue().getAsJsonObject();
                float[] uv = json.has("uv") ? numbers(json.get("uv"), 4) : positional(face.getKey(), numbers(element.get("from"), 3), numbers(element.get("to"), 3));
                if (uv == null || !(contain(uv, 0) | contain(uv, 1))) continue;
                JsonArray out = new JsonArray();
                for (float f : uv) out.add(f);
                json.add("uv", out);
                changed = true;
            }
        }
        return changed;
    }

    /** One axis ({@code uv[at]} to {@code uv[at + 2]}): a range wholly past the texture is moved back by whole textures, then cut at the edges. */
    private static boolean contain(float[] uv, int at) {
        float a = uv[at], b = uv[at + 2], low = Math.min(a, b), high = Math.max(a, b);
        if (low >= 0 && high <= 16) return false;
        float shift = low >= 16 ? 16 * (float) Math.floor(low / 16) : high <= 0 ? 16 * (float) (Math.ceil(high / 16) - 1) : 0;
        uv[at] = net.minecraft.util.Mth.clamp(a - shift, 0, 16);
        uv[at + 2] = net.minecraft.util.Mth.clamp(b - shift, 0, 16);
        return true;
    }

    /** The uv the game gives a face that names none (BlockElement.uvsByFace). */
    private static float[] positional(String face, float[] from, float[] to) {
        if (from == null || to == null) return null;
        return switch (face) {
            case "down" -> new float[] {from[0], 16 - to[2], to[0], 16 - from[2]};
            case "up" -> new float[] {from[0], from[2], to[0], to[2]};
            case "north" -> new float[] {16 - to[0], 16 - to[1], 16 - from[0], 16 - from[1]};
            case "south" -> new float[] {from[0], 16 - to[1], to[0], 16 - from[1]};
            case "west" -> new float[] {from[2], 16 - to[1], to[2], 16 - from[1]};
            case "east" -> new float[] {16 - to[2], 16 - to[1], 16 - from[2], 16 - from[1]};
            default -> null;
        };
    }

    private static float[] numbers(JsonElement e, int count) {
        if (e == null || !e.isJsonArray() || e.getAsJsonArray().size() != count) return null;
        float[] out = new float[count];
        try {
            for (int i = 0; i < count; i++) out[i] = e.getAsJsonArray().get(i).getAsFloat();
        } catch (RuntimeException notNumbers) {
            return null;
        }
        return out;
    }
}
