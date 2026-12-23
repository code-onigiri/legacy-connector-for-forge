package dev.modding.legacyconnector.compat.tinkers;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.Reader;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collection;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import legacyconnector.v1_12_2.net.minecraft.util.text.translation.I18n;
import legacyconnector.v1_7_10.net.minecraft.item.Item;
import legacyconnector.v1_7_10.net.minecraft.item.ItemStack;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Compat label, keyed by mod id {@code tconstruct}, client: the buttons for 1.12.2 add-ons' tools in the Tool Station and Tool Forge of Tinkers'
 * Construct 1.7.10. The slots show the 1.7.10 outlines of the parts, taken from the Stencil Table's buttons; a part 1.7.10 does not have shows none.
 */
final class ToolButtons1122 {
    private static final Logger LOG = LoggerFactory.getLogger("LegacyConnector/Tinkers1122On1710");
    private static final String API = "legacyconnector_relocated.sbs_1_12_2.slimeknights.tconstruct.";
    /** The empty slot in the station's sheet. */
    private static final int[] EMPTY = {8, 12};
    /** The 1.7.10 screens' slot layouts for three parts, and for four at the forge. */
    private static final int THREE = 0, FOUR = 4;

    private ToolButtons1122() {}

    /** @param parts 1.7.10 part item to the 1.12.2 part of its kind */
    static void add(ClassLoader loader, List<Tools1122On1710.Tool> tools, Map<Item, Object> parts) {
        try {
            Class<?> client = Class.forName("tconstruct.library.client.TConstructClientRegistry", true, loader);
            Map<Object, int[]> outlines = outlines(loader, client, parts);
            Method possible = Class.forName(API + "library.tinkering.PartMaterialType", true, loader).getMethod("getPossibleParts");
            for (Tools1122On1710.Tool tool : tools) {
                String name = String.valueOf(Tools1122On1710.name(tool.item())), picture = "gui/1122_tool_" + name.replaceAll("[^a-z0-9]+", "_");
                BufferedImage drawn = picture(name);
                if (drawn != null) OwnParts1122On1710.write(picture, Pictures1122.button(OwnParts1122On1710.image("tinker", "gui/icons"), drawn));
                int slots = tool.forgeOnly() ? 4 : 3;
                int[] x = new int[4], y = new int[4];
                for (int i = 0; i < 4; i++) {
                    int[] outline = EMPTY;
                    if (i < tool.components().size())
                        for (Object part : (Collection<?>) possible.invoke(tool.components().get(i))) outline = outlines.getOrDefault(part, outline);
                    x[i] = outline[0];
                    y[i] = outline[1];
                }
                String key = ((legacyconnector.v1_12_2.net.minecraft.item.Item) tool.item()).getTranslationKey();
                client.getMethod(tool.forgeOnly() ? "addTierTwoButton" : "addToolButton", int.class, int.class, int.class, int[].class, int[].class, String.class,
                        String.class, String.class, String.class).invoke(null, tool.components().size() > 3 ? FOUR : THREE, 0, 0, Arrays.copyOf(x, slots), Arrays.copyOf(y, slots),
                        I18n.translateToLocal(key + ".name"), I18n.translateToLocal(key + ".desc"), "tinker", "textures/" + picture + ".png");
            }
        } catch (ReflectiveOperationException | IOException | RuntimeException | LinkageError e) {
            LOG.warn("The tool stations have no buttons for the tools of 1.12.2 add-ons", e);
        }
    }

    /** 1.12.2 part to its outline in 1.7.10's sheet. */
    private static Map<Object, int[]> outlines(ClassLoader loader, Class<?> client, Map<Item, Object> parts) throws ReflectiveOperationException {
        Object wood = Class.forName("tconstruct.tools.TinkerTools", true, loader).getField("woodPattern").get(null);
        Method stencil = Class.forName("tconstruct.library.crafting.StencilBuilder", true, loader).getMethod("getStencil", int.class);
        Map<Integer, int[]> byPattern = new java.util.HashMap<>();
        for (String list : new String[] {"stencilButtons", "stencilButtons2"}) {
            for (Object button : (Collection<?>) client.getField(list).get(null)) {
                int index = (Integer) Tinkers1122On1710.field(button, "stencilIndex");
                if (index < 0 || !(stencil.invoke(null, index) instanceof ItemStack s) || s.getItem() != wood) continue;
                byPattern.put(s.getItemDamage(), new int[] {(Integer) Tinkers1122On1710.field(button, "buttonIconX"), (Integer) Tinkers1122On1710.field(button, "buttonIconY")});
            }
        }
        Method mapping = Class.forName("tconstruct.library.TConstructRegistry", true, loader).getMethod("getPartMapping", Item.class, int.class, int.class);
        Map<Object, int[]> outlines = new IdentityHashMap<>();
        for (var e : byPattern.entrySet()) {
            // of stone or wood: every kind of part can be cut of one of them
            for (int material = 0; material < 2; material++)
                if (mapping.invoke(null, wood, e.getKey(), material) instanceof ItemStack part && parts.get(part.getItem()) != null) outlines.put(parts.get(part.getItem()), e.getValue());
        }
        return outlines;
    }

    /** The layers of the tool's own model on top of each other, without a material's colour. */
    private static BufferedImage picture(String name) throws IOException {
        int colon = name.indexOf(':');
        Path model = OwnParts1122On1710.resource(name.substring(0, colon), "models/item/tools/" + name.substring(colon + 1) + ".tcon.json");
        if (model == null) return null;
        try (Reader in = Files.newBufferedReader(model)) {
            JsonObject textures = JsonParser.parseReader(in).getAsJsonObject().getAsJsonObject("textures");
            BufferedImage out = null;
            for (int i = 0; textures.has("layer" + i); i++) {
                String layer = textures.get("layer" + i).getAsString();
                int at = layer.indexOf(':');
                BufferedImage image = at < 0 ? null : OwnParts1122On1710.image(layer.substring(0, at), layer.substring(at + 1));
                if (image == null) continue;
                if (out == null) out = new BufferedImage(image.getWidth(), image.getWidth(), BufferedImage.TYPE_INT_ARGB);
                var g = out.createGraphics();
                g.drawImage(image, 0, 0, null);
                g.dispose();
            }
            return out;
        }
    }
}
