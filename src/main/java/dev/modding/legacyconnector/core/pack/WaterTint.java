package dev.modding.legacyconnector.core.pack;

import java.awt.image.BufferedImage;
import java.awt.image.Raster;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import javax.imageio.ImageIO;

/**
 * The vanilla water textures in the default water colour, as they were before 1.13 made them grey and tinted them in code. The files are greyscale
 * PNGs: colours written back into the image read from one turn grey again, and {@code getRGB} brightens its values (Java takes grey as linear), so
 * the grey is read as stored and the result is an image of its own.
 */
public final class WaterTint {
    private static final int WATER = 0x3F76E4;

    private WaterTint() {}

    /** {@code png} multiplied by the default water colour, alpha kept. */
    public static byte[] tint(byte[] png) throws IOException {
        BufferedImage image = ImageIO.read(new ByteArrayInputStream(png));
        if (image == null) throw new IOException("not an image");
        BufferedImage result = new BufferedImage(image.getWidth(), image.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Raster raster = image.getRaster();
        int bands = raster.getNumBands();
        boolean grey = image.getColorModel().getColorSpace().getType() == java.awt.color.ColorSpace.TYPE_GRAY && bands <= 2
                && image.getColorModel().getComponentSize(0) == 8;
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                int p;
                if (grey) {
                    int v = raster.getSample(x, y, 0);
                    p = (bands == 2 ? raster.getSample(x, y, 1) : 255) << 24 | v << 16 | v << 8 | v;
                } else p = image.getRGB(x, y);
                int r = (p >> 16 & 255) * (WATER >> 16 & 255) / 255, g = (p >> 8 & 255) * (WATER >> 8 & 255) / 255, b = (p & 255) * (WATER & 255) / 255;
                result.setRGB(x, y, p & 0xFF000000 | r << 16 | g << 8 | b);
            }
        }
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        ImageIO.write(result, "png", bytes);
        return bytes.toByteArray();
    }
}
