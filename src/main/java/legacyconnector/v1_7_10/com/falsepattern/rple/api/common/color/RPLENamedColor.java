package legacyconnector.v1_7_10.com.falsepattern.rple.api.common.color;

/** A color with a palette name ({@code domain:name}). */
public interface RPLENamedColor {
    String paletteColorName();

    short rgb16();
}
