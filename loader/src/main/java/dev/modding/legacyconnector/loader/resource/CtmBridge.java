package dev.modding.legacyconnector.loader.resource;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;

/**
 * The 1.12 Connected Textures Mod keeps its settings in a texture's {@code .png.mcmeta} ({@code "ctm": {"type": ..., "textures": [...],
 * "extra": {...}}}) and its own model loader picks the tile. Without that loader the block atlas stitches the whole sheet of a texture that is a
 * sheet itself (Chisel's 48x48 "bricks-chaotic" is nine variants) as one sprite and squeezes it onto a face, and connected textures never connect.
 * This bridge cuts every sheet into tiles and describes them in the OptiFine format, beside the tiles under {@code optifine/ctm}: the modern
 * connected textures mod Continuity reads it, and without Continuity the runtime draws it itself (ConnectedTextures1122).
 *
 * <ul>
 * <li>{@code random}: N x N variants, {@code method=random}</li>
 * <li>{@code pattern}: N x N tiles of one picture, {@code method=repeat}</li>
 * <li>{@code ctm}: the face itself plus a 2 x 2 sheet (no border, vertical, horizontal, inner corners), {@code method=ctm_compact}</li>
 * <li>{@code ctmh}: a 2 x 2 sheet (alone, middle, right neighbour only, left neighbour only), {@code method=horizontal}</li>
 * <li>{@code pillar}/{@code ctmv}: the cap plus a 2 x 2 sheet of the sides (alone, top end, middle, bottom end), {@code method=vertical}</li>
 * <li>{@code sctm}: a 2 x 2 sheet (bordered, horizontal, vertical, inside) with one whole tile per face, {@code method=ctm}</li>
 * <li>{@code ar}: a 2 x 2 sheet whose column alternates from block to block and whose row is random, a fixed {@code method=repeat} field</li>
 * </ul>
 *
 * The sprite of a texture that is a sheet becomes the sheet's first tile. Animated sheets (a strip of square frames) are cut frame by frame.
 */
final class CtmBridge {
    private static final Pattern TEXTURE = Pattern.compile("assets/([^/]+)/textures/(blocks?)/(.+)[.]png([.]mcmeta)?");

    private record Sheet(String namespace, String folder, String path, byte[] png, byte[] meta) {}

    private final Map<String, byte[]> pngs = new LinkedHashMap<>();
    private final Map<String, byte[]> metas = new LinkedHashMap<>();

    /** Records a block texture or its .mcmeta (the file is still written as it is; {@link #apply} replaces what it converts). */
    void offer(String modernPath, byte[] data) {
        Matcher m = TEXTURE.matcher(modernPath);
        if (!m.matches()) return;
        if (m.group(4) != null) metas.put(modernPath.substring(0, modernPath.length() - ".mcmeta".length()), data);
        else pngs.put(modernPath, data);
    }

    void apply(Map<String, byte[]> output) {
        for (var meta : metas.entrySet()) {
            byte[] png = pngs.get(meta.getKey());
            Matcher m = TEXTURE.matcher(meta.getKey());
            if (png == null || !m.matches()) continue;
            try {
                convert(new Sheet(m.group(1), m.group(2), m.group(3), png, meta.getValue()), output);
            } catch (IOException | RuntimeException e) {
                // a texture this cannot slice keeps its sheet
            }
        }
    }

    /** Side of the field an {@code ar} sheet repeats over. */
    private static final int ALTERNATING_FIELD = 8;

    /**
     * The tile of a {@code sctm} sheet for each of the 47 tiles of the connected textures format: 3 (inside) when all eight neighbours connect,
     * 1 when the left and right ones do, 2 when those above and below do, else 0 (four connected sides with an open corner included).
     */
    private static final int[] SIMPLE_OF_47 = {0, 0, 1, 0, 0, 0, 2, 1, 0, 0, 0, 0, 0, 0, 1, 0, 0, 0, 1, 2, 0, 0, 0, 0, 2, 2, 3, 2, 2, 1, 2, 1, 0, 0, 0, 0, 0, 0,
            1, 0, 1, 2, 1, 2, 0, 0, 0};

    private void convert(Sheet sheet, Map<String, byte[]> output) throws IOException {
        JsonElement root = JsonParser.parseString(new String(sheet.meta(), StandardCharsets.UTF_8));
        if (!root.isJsonObject() || !root.getAsJsonObject().has("ctm") || !root.getAsJsonObject().get("ctm").isJsonObject()) return;
        JsonObject ctm = root.getAsJsonObject().getAsJsonObject("ctm");
        if (!ctm.has("type") || !ctm.get("type").isJsonPrimitive()) return;
        JsonObject extra = ctm.has("extra") && ctm.get("extra").isJsonObject() ? ctm.getAsJsonObject("extra") : new JsonObject();
        JsonElement animation = root.getAsJsonObject().get("animation");
        String sprite = "assets/" + sheet.namespace() + "/textures/" + sheet.folder() + "/" + sheet.path() + ".png";
        String dir = "assets/minecraft/optifine/ctm/legacyconnector/" + sheet.namespace() + "/" + sheet.folder() + "_" + sheet.path().replace('/', '_') + "/";
        StringBuilder props = new StringBuilder();
        props.append("matchTiles=").append(sheet.namespace()).append(':').append(sheet.folder()).append('/').append(sheet.path()).append('\n');
        switch (ctm.get("type").getAsString().toLowerCase(Locale.ROOT)) {
            case "random", "r" -> {
                int size = size(extra, 2);
                Tiles tiles = Tiles.cut(sheet.png(), animation, size);
                if (tiles == null) return;
                for (int i = 0; i < size * size; i++) tiles.put(output, dir + i + ".png", i);
                tiles.sprite(output, sprite);
                props.append("method=random\ntiles=0-").append(size * size - 1).append("\nsymmetry=none\n");
            }
            case "pattern", "v" -> {
                int size = size(extra, 0);
                Tiles tiles = Tiles.cut(sheet.png(), animation, size);
                if (tiles == null) return;
                for (int i = 0; i < size * size; i++) tiles.put(output, dir + i + ".png", i);
                tiles.sprite(output, sprite);
                props.append("method=repeat\ntiles=0-").append(size * size - 1).append("\nwidth=").append(size).append("\nheight=").append(size).append('\n');
            }
            case "ar" -> {
                Tiles tiles = Tiles.cut(sheet.png(), animation, 2);
                if (tiles == null) return;
                for (int i = 0; i < 4; i++) tiles.put(output, dir + i + ".png", i);
                tiles.sprite(output, sprite);
                java.util.Random rows = new java.util.Random(ALTERNATING_FIELD);
                StringBuilder field = new StringBuilder();
                for (int y = 0; y < ALTERNATING_FIELD; y++) {
                    for (int x = 0; x < ALTERNATING_FIELD; x++) field.append(field.isEmpty() ? "" : " ").append(rows.nextInt(2) * 2 + (x + y) % 2);
                }
                props.append("method=repeat\ntiles=").append(field).append("\nwidth=").append(ALTERNATING_FIELD).append("\nheight=").append(ALTERNATING_FIELD).append('\n');
            }
            case "ctm" -> {
                Part part = part(sheet, ctm);
                Tiles tiles = part == null ? null : Tiles.cut(part.png(), part.animation(), 2);
                Tiles face = Tiles.cut(sheet.png(), animation, 1);
                if (tiles == null || face == null) return;
                face.put(output, dir + "0.png", 0);
                tiles.put(output, dir + "1.png", 0);
                tiles.put(output, dir + "2.png", 1);
                tiles.put(output, dir + "3.png", 2);
                tiles.put(output, dir + "4.png", 3);
                props.append("method=ctm_compact\ntiles=0-4\n").append(connection(extra, true));
            }
            case "ctmh", "ctm_horizontal" -> {
                Tiles tiles = Tiles.cut(sheet.png(), animation, 2);
                if (tiles == null) return;
                tiles.put(output, dir + "0.png", 2);
                tiles.put(output, dir + "1.png", 1);
                tiles.put(output, dir + "2.png", 3);
                tiles.put(output, dir + "3.png", 0);
                tiles.sprite(output, sprite);
                props.append("method=horizontal\ntiles=0-3\n").append(connection(extra, true));
            }
            case "pillar", "ctmv" -> {
                Part part = part(sheet, ctm);
                Tiles tiles = part == null ? null : Tiles.cut(part.png(), part.animation(), 2);
                if (tiles == null) return;
                tiles.put(output, dir + "0.png", 3);
                tiles.put(output, dir + "1.png", 2);
                tiles.put(output, dir + "2.png", 1);
                tiles.put(output, dir + "3.png", 0);
                props.append("method=vertical\ntiles=0-3\nfaces=sides\n").append(connection(extra, false));
            }
            case "sctm", "ctm_simple" -> {
                Tiles tiles = Tiles.cut(sheet.png(), animation, 2);
                if (tiles == null) return;
                for (int i = 0; i < 4; i++) tiles.put(output, dir + i + ".png", i);
                tiles.sprite(output, sprite);
                StringBuilder list = new StringBuilder();
                for (int tile : SIMPLE_OF_47) list.append(list.isEmpty() ? "" : " ").append(tile);
                // legacyconnectorSimple: the runtime picks among the four tiles itself
                props.append("method=ctm\nlegacyconnectorSimple=true\ntiles=").append(list).append('\n').append(connection(extra, false));
            }
            default -> {
                return;
            }
        }
        output.put(dir + "ctm.properties", props.toString().getBytes(StandardCharsets.UTF_8));
    }

    private static int size(JsonObject extra, int fallback) {
        return extra.has("size") ? extra.get("size").getAsInt() : fallback;
    }

    /** How neighbours connect: the same state (the block alone with {@code ignore_states}), and not where a block in front covers the seam. */
    private static String connection(JsonObject extra, boolean seams) {
        if (extra.has("connect_inside")) seams = !extra.get("connect_inside").getAsBoolean();
        boolean block = extra.has("ignore_states") && extra.get("ignore_states").getAsBoolean();
        return "connect=" + (block ? "block" : "state") + "\ninnerSeams=" + seams + "\n";
    }

    private record Part(byte[] png, JsonElement animation) {}

    /** The second texture of a two-texture type (the first entry of {@code textures}), or null when the jar does not have it. */
    private Part part(Sheet sheet, JsonObject ctm) {
        if (!ctm.has("textures") || !ctm.get("textures").isJsonArray() || ctm.getAsJsonArray("textures").isEmpty()) return null;
        String name = ctm.getAsJsonArray("textures").get(0).getAsString().toLowerCase(Locale.ROOT);
        int colon = name.indexOf(':');
        String path = name.substring(colon + 1);
        String base = "assets/" + (colon <= 0 ? "minecraft" : name.substring(0, colon)) + "/textures/";
        // the converter may have moved blocks/ to block/: the sheet lies in the folder its texture lies in
        String moved = path.replaceFirst("^blocks?/", sheet.folder() + "/");
        for (String key : new String[] {base + path + ".png", base + moved + ".png"}) {
            byte[] png = pngs.get(key);
            if (png == null) continue;
            JsonElement animation = null;
            byte[] meta = metas.get(key);
            if (meta != null) {
                JsonElement root = JsonParser.parseString(new String(meta, StandardCharsets.UTF_8));
                if (root.isJsonObject()) animation = root.getAsJsonObject().get("animation");
            }
            return new Part(png, animation);
        }
        return null;
    }

    /** A sheet of {@code size} x {@code size} tiles, with every frame of an animated one. */
    private record Tiles(BufferedImage image, int size, int frames, JsonElement animation) {
        /** Null when the image is no such sheet. */
        static Tiles cut(byte[] png, JsonElement animation, int size) throws IOException {
            if (size < 1 || size > 8) return null;
            BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
            if (image == null || image.getWidth() % size != 0) return null;
            int frames = 1;
            if (animation != null && animation.isJsonObject()) {
                // frames of a size of their own do not have to be square
                if (animation.getAsJsonObject().has("width") || animation.getAsJsonObject().has("height")) return null;
                if (image.getHeight() % image.getWidth() != 0) return null;
                frames = image.getHeight() / image.getWidth();
            } else if (image.getWidth() != image.getHeight()) return null;
            return new Tiles(image, size, frames, animation != null && animation.isJsonObject() ? animation : null);
        }

        /** Writes a tile (row by row from the top left), with the animation of its sheet. */
        void put(Map<String, byte[]> output, String path, int index) throws IOException {
            output.put(path, write(tile(index)));
            if (animation != null) {
                JsonObject meta = new JsonObject();
                meta.add("animation", animation);
                output.put(path + ".mcmeta", meta.toString().getBytes(StandardCharsets.UTF_8));
            }
        }

        /** The sprite of the texture itself: the first tile (an animation keeps its .mcmeta, the strip has as many frames as before). */
        void sprite(Map<String, byte[]> output, String path) throws IOException {
            output.put(path, write(tile(0)));
        }

        private BufferedImage tile(int index) {
            int full = image.getWidth(), side = full / size, x = index % size * side, y = index / size * side;
            BufferedImage out = new BufferedImage(side, side * frames, BufferedImage.TYPE_INT_ARGB);
            for (int frame = 0; frame < frames; frame++) {
                for (int py = 0; py < side; py++) {
                    for (int px = 0; px < side; px++) out.setRGB(px, frame * side + py, image.getRGB(x + px, frame * full + y + py));
                }
            }
            return out;
        }
    }

    private static byte[] write(BufferedImage image) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }
}
