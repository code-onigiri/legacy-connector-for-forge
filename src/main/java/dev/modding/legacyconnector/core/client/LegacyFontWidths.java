package dev.modding.legacyconnector.core.client;

/** The legacy clients' measurement of a 16x16 glyph sheet ({@code FontRenderer.readFontTexture}, the same from 1.6 to 1.12). */
public final class LegacyFontWidths {
    private LegacyFontWidths() {}

    /**
     * Fills {@code charWidth} (256 entries) from the sheet's pixels, row by row, alpha in the top byte: a glyph is as wide as its last
     * column with an opaque pixel, on the 8 pixel scale, plus one; the space is 4.
     */
    public static void measure(int[] argb, int w, int h, int[] charWidth) {
        int cellH = h / 16, cellW = w / 16;
        if (cellW == 0 || cellH == 0) return;
        float scale = 8.0F / cellW;
        for (int i = 0; i < 256; ++i) {
            int col = i % 16, row = i / 16;
            int x;
            for (x = cellW - 1; x >= 0; --x) {
                int px = col * cellW + x;
                boolean blank = true;
                for (int y = 0; y < cellH && blank; ++y) {
                    if ((argb[px + (row * cellH + y) * w] >>> 24) != 0) blank = false;
                }
                if (!blank) break;
            }
            ++x;
            charWidth[i] = (int) (0.5D + x * scale) + 1;
        }
        charWidth[32] = 4;
    }
}
