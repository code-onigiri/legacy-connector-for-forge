package legacyconnector.v1_7_10.com.falsepattern.rple.api.common.color;

/**
 * The named colors mods use. The values here are Legacy Connector's own (the vanilla dye colors at 4 bits per channel, the DIM ones at half);
 * when the user's RPLE jar is in the mods folder its own values are used instead ({@link #mcc$adopt}).
 */
public enum DefaultColor implements RPLENamedColor {
    WHITE(0xFFF),
    ORANGE(0xF81),
    MAGENTA(0xC5B),
    LIGHT_BLUE(0x4BD),
    YELLOW(0xFD4),
    LIME(0x8C2),
    PINK(0xF9A),
    GRAY(0x455),
    LIGHT_GRAY(0xAA9),
    CYAN(0x1AA),
    PURPLE(0x83B),
    BLUE(0x44A),
    BROWN(0x853),
    GREEN(0x672),
    RED(0xB32),
    BLACK(0x222),
    DIM_WHITE(0x777),
    DIM_ORANGE(0x740),
    DIM_MAGENTA(0x625),
    DIM_LIGHT_BLUE(0x256),
    DIM_YELLOW(0x762),
    DIM_LIME(0x461),
    DIM_PINK(0x745),
    DIM_GRAY(0x222),
    DIM_LIGHT_GRAY(0x554),
    DIM_CYAN(0x055),
    DIM_PURPLE(0x415),
    DIM_BLUE(0x225),
    DIM_BROWN(0x421),
    DIM_GREEN(0x331),
    DIM_RED(0x511),
    DIM_BLACK(0x111),
    TORCH_LIGHT(0xEB8),
    ERROR(0xF00);

    public static final String DEFAULT_COLOR_DOMAIN = "default";
    private static final DefaultColor[] ALL = values();

    private volatile short rgb16;

    DefaultColor(int rgb16) {
        this.rgb16 = (short) rgb16;
    }

    @Override
    public String paletteColorName() {
        return DEFAULT_COLOR_DOMAIN + ":" + name().toLowerCase(java.util.Locale.ROOT);
    }

    @Override
    public short rgb16() {
        return rgb16;
    }

    /** The color of a vanilla dye or wool metadata value. */
    public static DefaultColor fromVanillaBlockMeta(int blockMeta) {
        return ALL[blockMeta & 15];
    }

    /** Takes the values of the user's RPLE jar (constant name to {@code 0xRGB}). */
    public static void mcc$adopt(java.util.Map<String, Integer> values) {
        for (DefaultColor c : ALL) {
            Integer v = values.get(c.name());
            if (v != null && v >= 0 && v <= 0xFFF) c.rgb16 = (short) (int) v;
        }
    }
}
