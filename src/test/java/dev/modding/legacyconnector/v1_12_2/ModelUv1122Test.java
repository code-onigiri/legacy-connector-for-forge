package dev.modding.legacyconnector.v1_12_2;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.junit.jupiter.api.Test;

/** A model face reads its own texture only, never the one beside it in the atlas. */
class ModelUv1122Test {
    private static JsonObject element(String from, String to, String faces) {
        return JsonParser.parseString("{\"elements\":[{\"from\":" + from + ",\"to\":" + to + ",\"faces\":{" + faces + "}}]}").getAsJsonObject();
    }

    private static String uv(JsonObject model, String face) {
        return model.getAsJsonArray("elements").get(0).getAsJsonObject().getAsJsonObject("faces").getAsJsonObject(face).get("uv").toString();
    }

    @Test void aUvPastTheTextureEndsAtItsEdge() {
        var model = element("[1,-2,1]", "[2,16,2]", "\"north\":{\"uv\":[0,0,1,18],\"texture\":\"#a\"},\"south\":{\"uv\":[1,-3,0,16],\"texture\":\"#a\"}");
        assertTrue(ModelUv1122.contain(model));
        assertEquals("[0.0,0.0,1.0,16.0]", uv(model, "north"));
        assertEquals("[1.0,0.0,0.0,16.0]", uv(model, "south"), "a mirrored face stays mirrored");
    }

    @Test void aUvWhollyPastTheTextureIsMovedBack() {
        var model = element("[0,0,0]", "[16,16,16]", "\"up\":{\"uv\":[16,-8,24,-4],\"texture\":\"#a\"}");
        assertTrue(ModelUv1122.contain(model));
        assertEquals("[0.0,8.0,8.0,12.0]", uv(model, "up"));
    }

    @Test void aFaceWithoutUvOutsideTheBlockGetsOne() {
        var model = element("[2,-2,3]", "[4,10,5]", "\"west\":{\"texture\":\"#a\"}");
        assertTrue(ModelUv1122.contain(model));
        assertEquals("[3.0,6.0,5.0,16.0]", uv(model, "west"));
    }

    @Test void aModelInsideItsTexturesStaysAsItIs() {
        var model = element("[0,0,0]", "[16,16,16]", "\"up\":{\"uv\":[0,0,16,16],\"texture\":\"#a\"},\"down\":{\"texture\":\"#a\"}");
        String before = model.toString();
        assertFalse(ModelUv1122.contain(model));
        assertFalse(ModelUv1122.contain(JsonParser.parseString("{\"parent\":\"block/cube_all\"}").getAsJsonObject()));
        assertEquals(before, model.toString());
    }
}
