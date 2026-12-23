package dev.modding.legacyconnector.v1_7_10.client;

/**
 * The quads of vanilla's old painting renderer (the same in 1.7.10 and 1.8 to 1.12.2): one box per 16x16 pixels of the picture, the front from the
 * picture's place on the 256x256 painting sheet, the back and the edges from the sheet's wooden back at (192, 0). In pixels, centred.
 */
public final class PaintingQuads {
    private PaintingQuads() {}

    public interface Sink {
        void vertex(double x, double y, double z, double u, double v, float nx, float ny, float nz);
    }

    /** Four {@code vertex} calls per quad, six quads per 16x16 pixels. */
    public static void emit(int width, int height, int offsetX, int offsetY, Sink out) {
        float left = -width / 2.0F, bottom = -height / 2.0F, d = 0.5F;
        float bu0 = 0.75F, bu1 = 0.8125F, bv0 = 0.0F, bv1 = 0.0625F, edge = 0.001953125F, side = 0.7519531F;
        for (int i = 0; i < width / 16; i++) {
            for (int j = 0; j < height / 16; j++) {
                float x1 = left + (i + 1) * 16, x0 = left + i * 16, y1 = bottom + (j + 1) * 16, y0 = bottom + j * 16;
                float u0 = (offsetX + width - i * 16) / 256.0F, u1 = (offsetX + width - (i + 1) * 16) / 256.0F;
                float v0 = (offsetY + height - j * 16) / 256.0F, v1 = (offsetY + height - (j + 1) * 16) / 256.0F;
                out.vertex(x1, y0, -d, u1, v0, 0, 0, -1);
                out.vertex(x0, y0, -d, u0, v0, 0, 0, -1);
                out.vertex(x0, y1, -d, u0, v1, 0, 0, -1);
                out.vertex(x1, y1, -d, u1, v1, 0, 0, -1);

                out.vertex(x1, y1, d, bu0, bv0, 0, 0, 1);
                out.vertex(x0, y1, d, bu1, bv0, 0, 0, 1);
                out.vertex(x0, y0, d, bu1, bv1, 0, 0, 1);
                out.vertex(x1, y0, d, bu0, bv1, 0, 0, 1);

                out.vertex(x1, y1, -d, bu0, edge, 0, 1, 0);
                out.vertex(x0, y1, -d, bu1, edge, 0, 1, 0);
                out.vertex(x0, y1, d, bu1, edge, 0, 1, 0);
                out.vertex(x1, y1, d, bu0, edge, 0, 1, 0);

                out.vertex(x1, y0, d, bu0, edge, 0, -1, 0);
                out.vertex(x0, y0, d, bu1, edge, 0, -1, 0);
                out.vertex(x0, y0, -d, bu1, edge, 0, -1, 0);
                out.vertex(x1, y0, -d, bu0, edge, 0, -1, 0);

                out.vertex(x1, y1, d, side, bv0, -1, 0, 0);
                out.vertex(x1, y0, d, side, bv1, -1, 0, 0);
                out.vertex(x1, y0, -d, side, bv1, -1, 0, 0);
                out.vertex(x1, y1, -d, side, bv0, -1, 0, 0);

                out.vertex(x0, y1, -d, side, bv0, 1, 0, 0);
                out.vertex(x0, y0, -d, side, bv1, 1, 0, 0);
                out.vertex(x0, y0, d, side, bv1, 1, 0, 0);
                out.vertex(x0, y1, d, side, bv0, 1, 0, 0);
            }
        }
    }
}
