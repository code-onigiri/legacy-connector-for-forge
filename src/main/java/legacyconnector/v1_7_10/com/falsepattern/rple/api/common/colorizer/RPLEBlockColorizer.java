package legacyconnector.v1_7_10.com.falsepattern.rple.api.common.colorizer;

import legacyconnector.v1_7_10.com.falsepattern.rple.api.common.color.RPLENamedColor;

/** Collects the colors of one block (or one metadata value of it); {@link #apply} stores them. */
public interface RPLEBlockColorizer {
    default RPLEBlockColorizer brightness(int rgb16) {
        return brightness((short) rgb16);
    }

    RPLEBlockColorizer brightness(short color);

    RPLEBlockColorizer brightness(RPLENamedColor color);

    default RPLEBlockColorizer translucency(int rgb16) {
        return translucency((short) rgb16);
    }

    RPLEBlockColorizer translucency(short color);

    RPLEBlockColorizer translucency(RPLENamedColor color);

    void apply();
}
