package dev.modding.legacyconnector.compat.rple;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * The colors one source gives a legacy block: 4 bits per channel ({@code 0xRGB}), one for the whole block and one per metadata value, which
 * wins over it. {@link #NONE} where the source says nothing.
 */
final class BlockColors {
    static final int NONE = -1;

    private int base = NONE;
    private final int[] metas = new int[16];

    BlockColors() {
        Arrays.fill(metas, NONE);
    }

    void set(int meta, int color) {
        if (meta < 0) base = color;
        else if (meta < 16) metas[meta] = color; // world metadata has 4 bits: higher numbers never match a block
    }

    int base() {
        return base;
    }

    int at(int meta) {
        return metas[meta] != NONE ? metas[meta] : base;
    }

    /** A source's two tables, keyed by the legacy block id ({@code Mod:block}). */
    static final class Table {
        final Map<String, BlockColors> brightness = new LinkedHashMap<>();
        final Map<String, BlockColors> translucency = new LinkedHashMap<>();
        /** Entries that could not be understood (bad id, unknown palette name, a color computed at run time). */
        int unreadable;

        static void set(Map<String, BlockColors> map, BlockId id, int color) {
            map.computeIfAbsent(id.name(), k -> new BlockColors()).set(id.meta(), color);
        }

        /** Adds the blocks this table has nothing for: a block's colors always come from one source as a whole. */
        void fillFrom(Table other) {
            other.brightness.forEach(brightness::putIfAbsent);
            other.translucency.forEach(translucency::putIfAbsent);
            unreadable += other.unreadable;
        }

        /** Drops the blocks {@code other} has colors for. */
        void removeAll(Table other) {
            brightness.keySet().removeAll(other.brightness.keySet());
            translucency.keySet().removeAll(other.translucency.keySet());
        }
    }

    /** {@code domain:name} or {@code domain:name:meta}; {@code meta} is -1 for the whole block. */
    record BlockId(String name, int meta) {
        static BlockId parse(String text) {
            if (text == null) return null;
            String[] parts = text.trim().split(":", -1);
            if (parts.length < 2 || parts.length > 3 || parts[0].isEmpty() || parts[1].isEmpty()) return null;
            int meta = -1;
            if (parts.length == 3) {
                try {
                    meta = Integer.parseInt(parts[2]);
                } catch (NumberFormatException ex) {
                    return null;
                }
                if (meta < 0) return null;
            }
            return new BlockId(parts[0] + ":" + parts[1], meta);
        }
    }
}
