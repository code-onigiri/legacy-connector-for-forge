package legacyconnector.v1_7_10.com.falsepattern.rple.api.common;

/** Colors are {@code 0xRGB} shorts, 4 bits per channel, red highest. */
public final class ServerColorHelper {
    public static final int COLOR_MIN = 0;
    public static final int COLOR_MAX = 15;
    public static final int CHANNEL_4BIT_MASK = 0xF;
    public static final int CHANNEL_4BIT_TO_RGB16_RED = 8;
    public static final int CHANNEL_4BIT_TO_RGB16_GREEN = 4;
    public static final int CHANNEL_4BIT_TO_RGB16_BLUE = 0;

    private ServerColorHelper() {}

    /** Each channel turned around (15 - c); -1 (no color) stays -1. */
    public static short RGB16OpacityTranslucentSwap(short val) {
        if (val == -1) return -1;
        return RGB16FromRGBChannel4Bit(invertColorComponent(red(val)), invertColorComponent(green(val)), invertColorComponent(blue(val)));
    }

    public static short RGB16FromRGBChannel4Bit(int red, int green, int blue) {
        return (short) ((red & 15) << 8 | (green & 15) << 4 | blue & 15);
    }

    public static int red(short rgb16) {
        return rgb16 >> 8 & 15;
    }

    public static int green(short rgb16) {
        return rgb16 >> 4 & 15;
    }

    public static int blue(short rgb16) {
        return rgb16 & 15;
    }

    /** The light level of a color: its brightest channel. */
    public static int lightValueFromRGB16(short rgb16) {
        return maxColorComponent(rgb16);
    }

    /** The opacity of a translucency color: what its most transparent channel holds back. */
    public static int lightOpacityFromRGB16(short rgb16) {
        return invertColorComponent(maxColorComponent(rgb16));
    }

    public static int clampColorComponent(int component) {
        return Math.max(COLOR_MIN, Math.min(COLOR_MAX, component));
    }

    public static int invertColorComponent(int component) {
        return COLOR_MAX - clampColorComponent(component);
    }

    public static int minColorComponent(short rgb16) {
        return minColorComponent(red(rgb16), green(rgb16), blue(rgb16));
    }

    public static int maxColorComponent(short rgb16) {
        return maxColorComponent(red(rgb16), green(rgb16), blue(rgb16));
    }

    public static int minColorComponent(int red, int green, int blue) {
        return Math.min(red, Math.min(green, blue));
    }

    public static int maxColorComponent(int red, int green, int blue) {
        return Math.max(red, Math.max(green, blue));
    }

    public static short max(short a, short b) {
        return RGB16FromRGBChannel4Bit(Math.max(red(a), red(b)), Math.max(green(a), green(b)), Math.max(blue(a), blue(b)));
    }
}
