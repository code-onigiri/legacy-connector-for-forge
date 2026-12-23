package dev.modding.legacyconnector.compat.tinkers;

import java.awt.image.BufferedImage;

/** Compat label, keyed by mod id {@code tconstruct}: pictures for what an add-on has no 1.7.10 picture of, made from the ones both mods ship. */
final class Pictures1122 {
    /** The size of a button in the 1.7.10 station's sheets. */
    private static final int BUTTON = 18;

    private Pictures1122() {}

    /** {@code blank} with the shape cut into it: the shape's area darker, its lower right edge lighter. */
    static BufferedImage cutOut(BufferedImage blank, BufferedImage shape) {
        if (blank == null) return null;
        int w = blank.getWidth(), h = blank.getHeight();
        BufferedImage out = new BufferedImage(w, h, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x++) {
                int base = blank.getRGB(x, y);
                if (base >>> 24 != 0) {
                    if (inside(shape, x, y, w, h)) base = scale(base, 0.45F);
                    else if (inside(shape, x - 1, y - 1, w, h)) base = scale(base, 1.2F);
                }
                out.setRGB(x, y, base);
            }
        }
        return out;
    }

    /** Whether the shape, at three quarters of its size in the middle, covers the pixel. */
    private static boolean inside(BufferedImage shape, int x, int y, int w, int h) {
        double sx = ((x + 0.5) / w - 0.125) / 0.75, sy = ((y + 0.5) / h - 0.125) / 0.75;
        if (sx < 0 || sy < 0 || sx >= 1 || sy >= 1) return false;
        int side = shape.getWidth(); // the first frame of an animated picture
        return shape.getRGB((int) (sx * side), Math.min(shape.getHeight() - 1, (int) (sy * side))) >>> 24 > 127;
    }

    private static int scale(int argb, float by) {
        int out = argb & 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) out |= Math.min(255, Math.round((argb >> shift & 255) * by)) << shift;
        return out;
    }

    /** The first icon cell {column, row} of a button sheet nothing is drawn in; the first cell when there is none. The last rows hold the frames. */
    static int[] free(BufferedImage sheet) {
        int side = BUTTON * Math.max(1, sheet.getWidth() / 256);
        for (int row = 0; row < 13 && (row + 1) * side <= sheet.getHeight(); row++) {
            for (int column = 0; (column + 1) * side <= sheet.getWidth(); column++) {
                boolean empty = true;
                for (int i = 0; empty && i < side * side; i++) empty = sheet.getRGB(column * side + i % side, row * side + i / side) >>> 24 == 0;
                if (empty) return new int[] {column, row};
            }
        }
        return new int[] {0, 0};
    }

    /** A copy of the 1.7.10 button sheet (its frames are needed) with the picture as its first icon. */
    static BufferedImage button(BufferedImage sheet, BufferedImage picture) {
        return button(sheet, picture, 0, 0);
    }

    /** The same with the picture in the given icon cell. */
    static BufferedImage button(BufferedImage sheet, BufferedImage picture, int column, int row) {
        if (sheet == null) return null;
        int unit = Math.max(1, sheet.getWidth() / 256), side = picture.getWidth();
        BufferedImage out = new BufferedImage(sheet.getWidth(), sheet.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < sheet.getHeight(); y++) for (int x = 0; x < sheet.getWidth(); x++) out.setRGB(x, y, sheet.getRGB(x, y));
        for (int y = 0; y < BUTTON * unit; y++) {
            for (int x = 0; x < BUTTON * unit; x++) {
                int px = x - unit, py = y - unit, size = 16 * unit;
                out.setRGB(column * BUTTON * unit + x, row * BUTTON * unit + y, px < 0 || py < 0 || px >= size || py >= size ? 0
                        : picture.getRGB(px * side / size, Math.min(picture.getHeight() - 1, py * side / size)));
            }
        }
        return out;
    }
}
