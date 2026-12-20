package dev.modding.legacyconnector.v1_7_10.client;

import java.util.ArrayList;
import java.util.List;
import legacyconnector.v1_7_10.net.minecraft.util.IIcon;

/**
 * Records where legacy GUI code draws icons ({@code Gui.drawTexturedModelRectFromIcon}) while a caller listens, in the coordinates the
 * code passed. Recipe viewers use it to find the fluids a recipe handler paints (a machine's tank drawn from the fluid's icon) and give
 * those areas the fluid's tooltip, which 1.7.10 handlers often left out. Render thread only.
 */
public final class IconDrawLog {
    private IconDrawLog() {}

    /** One icon drawn at {@code x, y} with the given size. */
    public record Drawn(int x, int y, int width, int height, IIcon icon) {
        public boolean contains(int px, int py) {
            return px >= x && py >= y && px < x + width && py < y + height;
        }
    }

    private static List<Drawn> current;

    public static void begin() {
        current = new ArrayList<>(4);
    }

    /** What was drawn since {@link #begin()}; stops recording. */
    public static List<Drawn> end() {
        List<Drawn> out = current;
        current = null;
        return out == null ? List.of() : out;
    }

    public static void record(int x, int y, IIcon icon, int width, int height) {
        List<Drawn> log = current;
        if (log != null && icon != null && width > 0 && height > 0 && log.size() < 64) log.add(new Drawn(x, y, width, height, icon));
    }
}
