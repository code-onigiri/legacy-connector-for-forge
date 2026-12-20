package legacyconnector.v1_7_10.com.falsepattern.rple.api.common.entity;

/** Implemented by entities that give off colored light: {@code 0xRGB}, or -1 to leave it to the registered functions. */
public interface RPLECustomEntityBrightness {
    short rple$getCustomBrightnessColor();
}
