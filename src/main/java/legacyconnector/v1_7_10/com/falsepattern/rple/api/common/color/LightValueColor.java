package legacyconnector.v1_7_10.com.falsepattern.rple.api.common.color;

/** The uncolored light of each vanilla level: level N is {@code 0xNNN}. */
public enum LightValueColor implements RPLENamedColor {
    LIGHT_VALUE_0, LIGHT_VALUE_1, LIGHT_VALUE_2, LIGHT_VALUE_3, LIGHT_VALUE_4, LIGHT_VALUE_5, LIGHT_VALUE_6, LIGHT_VALUE_7,
    LIGHT_VALUE_8, LIGHT_VALUE_9, LIGHT_VALUE_10, LIGHT_VALUE_11, LIGHT_VALUE_12, LIGHT_VALUE_13, LIGHT_VALUE_14, LIGHT_VALUE_15;

    public static final String LIGHT_LEVEL_COLOR_DOMAIN = "light_value";
    private static final LightValueColor[] ALL = values();

    @Override
    public String paletteColorName() {
        return LIGHT_LEVEL_COLOR_DOMAIN + ":" + ordinal();
    }

    @Override
    public short rgb16() {
        return (short) (ordinal() * 0x111);
    }

    public static LightValueColor fromVanillaLightValue(int vanillaLightValue) {
        return ALL[vanillaLightValue & 15];
    }

    public static LightValueColor fromVanillaLightOpacity(int vanillaLightOpacity) {
        return ALL[15 - (vanillaLightOpacity & 15)];
    }
}
