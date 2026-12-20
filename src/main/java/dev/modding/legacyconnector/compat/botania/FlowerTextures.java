package dev.modding.legacyconnector.compat.botania;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.server.packs.PackType;
import dev.modding.legacyconnector.core.pack.GeneratedPack;

/** The textures of 1.12.2 add-ons' flowers under the names the hosted 1.7.10 flower block's icons have: {@code flower_<name>}. */
public final class FlowerTextures {
    private static final Map<String, String> MODELS = new ConcurrentHashMap<>();

    private FlowerTextures() {}

    public static void register(String flower, String namespace, String path) {
        MODELS.put(flower, namespace + ":" + path);
    }

    static void install() {
        GeneratedPack.addLateContributor((type, out) -> {
            if (type != PackType.CLIENT_RESOURCES) return;
            MODELS.forEach((flower, model) -> {
                String texture = texture(model);
                if (texture == null) return;
                int c = texture.indexOf(':');
                String file = "assets/" + (c < 0 ? "minecraft" : texture.substring(0, c)) + "/textures/" + texture.substring(c + 1) + ".png";
                for (String name : new String[] {"flower_" + flower, "flower_" + flower + "_alt"}) {
                    String key = "assets/botania/textures/blocks/" + name.toLowerCase(java.util.Locale.ROOT) + ".png";
                    if (exists(key)) continue;
                    out.putIfAbsent(key, () -> read(file));
                }
            });
        });
    }

    /** The first texture of the model a blockstate file names (its defaults', or a model file's). */
    private static String texture(String model) {
        int c = model.indexOf(':');
        var json = json("assets/" + model.substring(0, c) + "/blockstates/" + model.substring(c + 1) + ".json");
        if (json == null) json = json("assets/" + model.substring(0, c) + "/models/block/" + model.substring(c + 1) + ".json");
        return json == null ? null : firstTexture(json);
    }

    private static String firstTexture(com.google.gson.JsonObject json) {
        for (var e : json.entrySet()) {
            if (!e.getValue().isJsonObject()) continue;
            var o = e.getValue().getAsJsonObject();
            if (e.getKey().equals("textures")) {
                for (var t : o.entrySet()) if (t.getValue().isJsonPrimitive() && !t.getValue().getAsString().startsWith("#")) return t.getValue().getAsString();
            }
            String inside = firstTexture(o);
            if (inside != null) return inside;
        }
        return null;
    }

    private static com.google.gson.JsonObject json(String file) {
        try (InputStream in = open(file)) {
            return in == null ? null : com.google.gson.JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject();
        } catch (IOException | RuntimeException e) {
            return null;
        }
    }

    private static boolean exists(String file) {
        try (InputStream in = open(file)) {
            return in != null;
        } catch (IOException e) {
            return false;
        }
    }

    private static InputStream open(String file) {
        return FlowerTextures.class.getClassLoader().getResourceAsStream(file);
    }

    private static byte[] read(String file) {
        try (InputStream in = open(file)) {
            return in == null ? null : in.readAllBytes();
        } catch (IOException e) {
            return null;
        }
    }
}
