package dev.modding.legacyconnector.v1_7_10.bridge;

import java.io.BufferedReader;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import legacyconnector.v1_7_10.net.minecraft.block.Block;
import legacyconnector.v1_7_10.net.minecraft.util.IIcon;

/**
 * The icon fields of 1.7.10's vanilla block classes ({@code BlockGrass.field_149993_M}, {@code BlockFurnace.iconFront},
 * {@code BlockColored.field_150033_a}...) as vanilla's registerBlockIcons left them, on the vanilla wrapper blocks. Mods read them
 * straight from the vanilla instances through access transformers (a snowy grass block whose sides are
 * {@code Blocks.grass.field_149993_M}); the wrappers never run registerBlockIcons, so without this every such field stayed null and
 * the mod's getIcon threw or drew the missing texture. The table ({@code legacyconnector/v1_7_10/vanilla-icon-fields.tsv}) lists the
 * fields under the names mods link to; the shim's own getIcon keeps the vanilla rule for wrappers, so filling them changes nothing
 * the game draws for vanilla blocks.
 */
public final class VanillaIconFields {
    private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger("LegacyConnector/Icons");
    private static final String[] COLORS = {"white", "orange", "magenta", "light_blue", "yellow", "lime", "pink", "gray", "silver", "cyan",
            "purple", "blue", "brown", "green", "red", "black"};

    private record Entry(String field, String[] icons, boolean array) {}

    private static Map<String, List<Entry>> table;

    private VanillaIconFields() {}

    /** Fills the null icon fields the table lists for the wrapper of {@code legacyName}; {@code icon} makes a vanilla icon from its 1.7.10 name. */
    public static void fill(Block block, String legacyName, Function<String, IIcon> icon) {
        if (block == null || legacyName == null) return;
        if (legacyName.startsWith("minecraft:")) legacyName = legacyName.substring("minecraft:".length());
        List<Entry> entries = table().get(legacyName);
        if (entries == null) return;
        for (Entry e : entries) {
            Field f = find(block.getClass(), e.field);
            if (f == null) {
                LOG.debug("No icon field {} on {} ({})", e.field, block.getClass().getName(), legacyName);
                continue;
            }
            try {
                f.setAccessible(true);
                Object owner = Modifier.isStatic(f.getModifiers()) ? null : block;
                if (!e.array) {
                    if (f.getType() == IIcon.class && f.get(owner) == null) f.set(owner, icon.apply(e.icons[0]));
                    continue;
                }
                if (f.getType() != IIcon[].class) continue;
                IIcon[] current = (IIcon[]) f.get(owner);
                // fields the build declared for the mods (ShimAccessWidener) start as empty arrays, not null
                if (current == null || current.length == 0) {
                    if (Modifier.isFinal(f.getModifiers())) continue;
                    current = new IIcon[e.icons.length];
                    f.set(owner, current);
                }
                for (int i = 0; i < current.length && i < e.icons.length; i++) {
                    if (current[i] == null) current[i] = icon.apply(e.icons[i]);
                }
            } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
                LOG.debug("Could not fill icon field {} of {}", e.field, legacyName, ex);
            }
        }
    }

    private static Field find(Class<?> c, String name) {
        for (; c != null && c != Object.class; c = c.getSuperclass()) {
            try {
                return c.getDeclaredField(name);
            } catch (NoSuchFieldException ignored) {
                // the superclass may declare it
            }
        }
        return null;
    }

    private static synchronized Map<String, List<Entry>> table() {
        if (table != null) return table;
        Map<String, List<Entry>> out = new HashMap<>();
        try (InputStream in = VanillaIconFields.class.getResourceAsStream("/legacyconnector/v1_7_10/vanilla-icon-fields.tsv")) {
            if (in != null) {
                BufferedReader r = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8));
                for (String line; (line = r.readLine()) != null; ) {
                    if (line.isEmpty() || line.charAt(0) == '#') continue;
                    String[] p = line.split("\t");
                    if (p.length < 4) continue;
                    boolean array = p[3].startsWith("[");
                    String spec = array ? p[3].substring(1) : p[3];
                    String[] icons;
                    if (spec.startsWith("COLORS:")) {
                        String prefix = spec.substring("COLORS:".length());
                        icons = new String[COLORS.length];
                        for (int i = 0; i < COLORS.length; i++) icons[i] = prefix + COLORS[i];
                    } else {
                        icons = spec.split(",");
                    }
                    out.computeIfAbsent(p[0], k -> new ArrayList<>()).add(new Entry(p[2], icons, array));
                }
            }
        } catch (java.io.IOException e) {
            LOG.warn("Could not read the vanilla icon field table: {}", e.toString());
        }
        table = out;
        return out;
    }
}
