package dev.modding.legacyconnector.v1_7_10.bridge;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

/**
 * What 1.7.10's own vanilla blocks and items held, per object: the constructor arguments and setters of Block.registerBlocks and
 * Item.registerItems (hardness, resistance, light, opacity, slipperiness, step sound, material, creative tab, neighbour brightness, random
 * ticks; tab, 3D rendering, enchantability) and the per-metadata answers of their classes (map colour, dropped item and damage, rarity; the
 * usual dropped quantity: the most common answer, where 1.7.10 rolled one). The shim's
 * vanilla objects are shells over the modern game, so their constructors take these from here instead of deriving them from the modern
 * block. Written by the vanilla oracle (tools/dev/oracle, {@code oracle-vanilla-1710.tsv} of a run with the oracle jar): 1.7.10's own
 * classes, run on the shim, report what they hold.
 */
public final class VanillaObjects1710 {
    /** A block's row; arrays are indexed by metadata. */
    public record BlockRow(float hardness, float resistance, int light, int opacity, float slipperiness, String sound, String material, String tab,
            boolean neighborBrightness, boolean randomTicks, int[] mapColor, int[] damageDropped, String[] itemDropped, int quantityDropped,
            boolean opaqueCube, boolean normalBlock, int renderType, int renderPass) {}

    /** An item's row; {@code rarity} is indexed by metadata. */
    public record ItemRow(String tab, boolean full3D, int enchantability, String[] rarity) {}

    private static final Map<String, BlockRow> BLOCKS = new HashMap<>();
    private static final Map<String, ItemRow> ITEMS = new HashMap<>();

    static {
        try (InputStream in = VanillaObjects1710.class.getResourceAsStream("/legacyconnector/v1_7_10/vanilla-objects.tsv")) {
            if (in != null) {
                BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                for (String line; (line = r.readLine()) != null; ) {
                    if (line.isEmpty() || line.startsWith("#")) continue;
                    String[] p = line.split("\t", -1);
                    if (p[0].equals("block") && p.length >= 20) {
                        BLOCKS.put(p[1], new BlockRow(Float.parseFloat(p[2]), Float.parseFloat(p[3]), Integer.parseInt(p[4]), Integer.parseInt(p[5]),
                                Float.parseFloat(p[6]), p[7], p[8], p[9], p[10].equals("1"), p[11].equals("1"), ints(p[12]), ints(p[13]),
                                p[14].split(",", -1), Integer.parseInt(p[15]), p[16].equals("1"), p[17].equals("1"), Integer.parseInt(p[18]),
                                Integer.parseInt(p[19])));
                    } else if (p[0].equals("item") && p.length >= 6) {
                        ITEMS.put(p[1], new ItemRow(p[2], p[3].equals("1"), Integer.parseInt(p[4]), p[5].split(",", -1)));
                    }
                }
            }
        } catch (java.io.IOException | RuntimeException e) {
            org.slf4j.LoggerFactory.getLogger("LegacyConnector").warn("1.7.10 vanilla object table not read: {}", e.toString());
        }
    }

    private VanillaObjects1710() {}

    private static int[] ints(String s) {
        String[] p = s.split(",", -1);
        int[] out = new int[p.length];
        for (int i = 0; i < p.length; i++) out[i] = Integer.parseInt(p[i]);
        return out;
    }

    private static String key(String legacyName) {
        return legacyName == null ? "" : legacyName.indexOf(':') < 0 ? "minecraft:" + legacyName : legacyName;
    }

    /** The row of a vanilla block ("stone" or "minecraft:stone"), or null for blocks 1.7.10 did not have. */
    public static BlockRow block(String legacyName) {
        return BLOCKS.get(key(legacyName));
    }

    /** The row of a vanilla item, or null. */
    public static ItemRow item(String legacyName) {
        return ITEMS.get(key(legacyName));
    }

    /** A public static field of the shim class by name (Material.wood, Block.soundTypeWood, CreativeTabs.tabBlock), or null. */
    public static Object constant(Class<?> owner, String field) {
        if (field == null || field.isEmpty() || field.equals("-")) return null;
        try {
            return owner.getField(field).get(null);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }
}
